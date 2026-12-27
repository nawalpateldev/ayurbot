<?php

namespace App\Http\Controllers\Api\V1\Admin;

use App\Http\Controllers\Controller;
use App\Models\Seller;
use App\Services\SellerLedgerService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

class AdminSellerFinanceController extends Controller
{
    public function __construct(private readonly SellerLedgerService $ledgerService) {}

    /**
     * Positive (+) = Transfer Due, Negative (-) = Recovery Due, Zero = Settled, Hold = On Hold.
     */
    public function balanceReport(Request $request): JsonResponse
    {
        $statusFilter = $request->query('status');
        $allSellers = Seller::withSum('ledgerEntries as balance_paise', 'amount_paise')->get()->map(function (Seller $s) {
            $bal = (int) ($s->balance_paise ?? 0);
            $status = match (true) {
                $s->payout_hold => 'on_hold',
                $bal > 0 => 'transfer_due',
                $bal < 0 => 'recovery_due',
                default => 'settled',
            };

            return [
                'id' => $s->id,
                'name' => $s->name,
                'region' => $s->region,
                'approval_status' => $s->approval_status,
                'payout_hold' => $s->payout_hold,
                'payout_hold_reason' => $s->payout_hold_reason,
                'balance_paise' => $bal,
                'balance_status' => $status,
            ];
        });

        $filtered = $statusFilter
            ? $allSellers->where('balance_status', $statusFilter)->values()
            : $allSellers->values();

        return response()->json([
            'kpis' => [
                'total_payable_paise' => $allSellers->where('balance_paise', '>', 0)->sum('balance_paise'),
                'total_recoverable_paise' => $allSellers->where('balance_paise', '<', 0)->sum('balance_paise'),
                'on_hold_count' => $allSellers->where('payout_hold', true)->count(),
                'settled_count' => $allSellers->where('balance_status', 'settled')->count(),
            ],
            'rows' => $filtered,
        ]);
    }

    public function ledger(Seller $seller): JsonResponse
    {
        return response()->json($seller->ledgerEntries()->paginate(40));
    }

    public function recordPayout(Request $request, Seller $seller): JsonResponse
    {
        $data = $request->validate([
            'amount_paise' => ['required', 'integer', 'min:100'],
            'method' => ['required', 'in:neft,imps,upi,bank_transfer'],
            'utr_reference' => ['required', 'string', 'min:4', 'max:80'],
            'reason_note' => ['required', 'string', 'min:3', 'max:300'],
            'idempotency_key' => ['required', 'string', 'min:8', 'max:100'],
        ]);

        return DB::transaction(function () use ($request, $seller, $data) {
            $existing = DB::table('seller_payouts')->where('idempotency_key', $data['idempotency_key'])->first();
            if ($existing) {
                $existingEntry = DB::table('seller_ledger_entries')->where('payout_id', $existing->id)->first();

                return response()->json(['payout_id' => $existing->id, 'ledger_entry' => $existingEntry], 200);
            }

            $locked = Seller::whereKey($seller->id)->lockForUpdate()->firstOrFail();
            abort_if($locked->payout_hold, 422, 'Payouts are currently on hold for this seller.');
            $balance = $locked->currentBalancePaise();
            abort_if($balance <= 0 || $data['amount_paise'] > $balance, 422, 'Amount exceeds available positive balance.');

            $payoutId = DB::table('seller_payouts')->insertGetId([
                'seller_id' => $locked->id,
                'direction' => 'payout_to_seller',
                'amount_paise' => $data['amount_paise'],
                'method' => $data['method'],
                'utr_reference' => trim($data['utr_reference']),
                'status' => 'completed',
                'approved_by_user_id' => $request->user()->id,
                'reason_note' => trim($data['reason_note']),
                'idempotency_key' => $data['idempotency_key'],
                'settled_at' => now(),
                'created_at' => now(),
                'updated_at' => now(),
            ]);

            $entry = $this->ledgerService->appendEntry(
                seller: $locked,
                entryType: 'payout_debit',
                amountPaise: -$data['amount_paise'],
                reasonNote: "Payout UTR {$data['utr_reference']}: {$data['reason_note']}",
                idempotencyKey: "ledger_{$data['idempotency_key']}",
                actorUserId: $request->user()->id,
                payoutId: $payoutId
            );

            $this->writeAudit(
                $request,
                'seller.payout_recorded',
                $locked->id,
                ['balance_paise' => $balance],
                ['balance_paise' => $entry->balance_after_paise, 'payout_id' => $payoutId, 'utr_reference' => trim($data['utr_reference'])],
                trim($data['reason_note'])
            );

            return response()->json(['payout_id' => $payoutId, 'ledger_entry' => $entry], 201);
        });
    }

    public function recordAdjustment(Request $request, Seller $seller): JsonResponse
    {
        $data = $request->validate([
            'entry_type' => ['required', 'in:refund_debit,manual_credit,manual_debit,recovery_credit'],
            'amount_paise' => ['required', 'integer', 'not_in:0'],
            'reason_note' => ['required', 'string', 'min:3', 'max:300'],
            'idempotency_key' => ['required', 'string', 'min:8', 'max:100'],
        ]);

        // Enforce expected sign so debit types cannot accidentally credit a seller.
        $signedAmount = match ($data['entry_type']) {
            'refund_debit', 'manual_debit' => -abs((int) $data['amount_paise']),
            'manual_credit', 'recovery_credit' => abs((int) $data['amount_paise']),
        };

        $entry = DB::transaction(function () use ($request, $seller, $data, $signedAmount) {
            $locked = Seller::whereKey($seller->id)->lockForUpdate()->firstOrFail();
            $before = $locked->currentBalancePaise();

            $created = $this->ledgerService->appendEntry(
                seller: $locked,
                entryType: $data['entry_type'],
                amountPaise: $signedAmount,
                reasonNote: trim($data['reason_note']),
                idempotencyKey: $data['idempotency_key'],
                actorUserId: $request->user()->id
            );

            $this->writeAudit(
                $request,
                'seller.ledger_adjusted',
                $locked->id,
                ['balance_paise' => $before],
                ['balance_paise' => $created->balance_after_paise, 'entry_type' => $data['entry_type'], 'amount_paise' => $signedAmount],
                trim($data['reason_note'])
            );

            return $created;
        });

        return response()->json($entry, 201);
    }

    public function setHold(Request $request, Seller $seller): JsonResponse
    {
        $data = $request->validate(['reason' => ['required', 'string', 'min:3', 'max:250']]);
        $reason = trim($data['reason']);

        DB::transaction(function () use ($request, $seller, $reason): void {
            $before = (bool) $seller->payout_hold;
            $seller->update(['payout_hold' => true, 'payout_hold_reason' => $reason]);
            $this->writeAudit(
                $request,
                'seller.payout_hold_set',
                $seller->id,
                ['payout_hold' => $before],
                ['payout_hold' => true],
                $reason
            );
        });

        return response()->json(['payout_hold' => true, 'reason' => $reason]);
    }

    public function releaseHold(Request $request, Seller $seller): JsonResponse
    {
        DB::transaction(function () use ($request, $seller): void {
            $before = (bool) $seller->payout_hold;
            $seller->update(['payout_hold' => false, 'payout_hold_reason' => null]);
            $this->writeAudit(
                $request,
                'seller.payout_hold_released',
                $seller->id,
                ['payout_hold' => $before],
                ['payout_hold' => false],
                'Payout hold released by administrator.'
            );
        });

        return response()->json(['payout_hold' => false]);
    }

    /**
     * @param  array<string, mixed>  $before
     * @param  array<string, mixed>  $after
     */
    private function writeAudit(Request $request, string $action, int $sellerId, array $before, array $after, string $reason): void
    {
        DB::table('audit_logs')->insert([
            'actor_user_id' => $request->user()->id,
            'actor_role' => $request->user()->role,
            'action' => $action,
            'target_type' => 'seller',
            'target_id' => $sellerId,
            'before_json' => json_encode($before),
            'after_json' => json_encode($after),
            'reason_note' => $reason,
            'ip_address' => $request->ip(),
            'created_at' => now(),
        ]);
    }
}
