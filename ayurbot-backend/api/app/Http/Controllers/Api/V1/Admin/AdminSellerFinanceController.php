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
        $sellers = Seller::withSum('ledgerEntries as balance_paise', 'amount_paise')->get()->map(function (Seller $s) {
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

        if ($statusFilter) {
            $sellers = $sellers->where('balance_status', $statusFilter)->values();
        }

        return response()->json([
            'kpis' => [
                'total_payable_paise' => $sellers->where('balance_paise', '>', 0)->sum('balance_paise'),
                'total_recoverable_paise' => $sellers->where('balance_paise', '<', 0)->sum('balance_paise'),
                'on_hold_count' => $sellers->where('payout_hold', true)->count(),
                'settled_count' => $sellers->where('balance_status', 'settled')->count(),
            ],
            'rows' => $sellers,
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
            'idempotency_key' => ['required', 'string', 'max:100'],
        ]);

        abort_if($seller->payout_hold, 422, 'Payouts are currently on hold for this seller.');
        $balance = $seller->currentBalancePaise();
        abort_if($balance <= 0 || $data['amount_paise'] > $balance, 422, 'Amount exceeds available positive balance.');

        return DB::transaction(function () use ($request, $seller, $data) {
            $payoutId = DB::table('seller_payouts')->insertGetId([
                'seller_id' => $seller->id,
                'direction' => 'payout_to_seller',
                'amount_paise' => $data['amount_paise'],
                'method' => $data['method'],
                'utr_reference' => $data['utr_reference'],
                'status' => 'completed',
                'approved_by_user_id' => $request->user()->id,
                'reason_note' => $data['reason_note'],
                'idempotency_key' => $data['idempotency_key'],
                'settled_at' => now(),
                'created_at' => now(),
                'updated_at' => now(),
            ]);

            $entry = $this->ledgerService->appendEntry(
                seller: $seller,
                entryType: 'payout_debit',
                amountPaise: -$data['amount_paise'],
                reasonNote: "Payout UTR {$data['utr_reference']}: {$data['reason_note']}",
                idempotencyKey: "ledger_{$data['idempotency_key']}",
                actorUserId: $request->user()->id,
                payoutId: $payoutId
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
            'idempotency_key' => ['required', 'string', 'max:100'],
        ]);

        $entry = $this->ledgerService->appendEntry(
            seller: $seller,
            entryType: $data['entry_type'],
            amountPaise: $data['amount_paise'],
            reasonNote: $data['reason_note'],
            idempotencyKey: $data['idempotency_key'],
            actorUserId: $request->user()->id
        );

        return response()->json($entry, 201);
    }

    public function setHold(Request $request, Seller $seller): JsonResponse
    {
        $data = $request->validate(['reason' => ['required', 'string', 'min:3', 'max:250']]);
        $seller->update(['payout_hold' => true, 'payout_hold_reason' => $data['reason']]);
        return response()->json(['payout_hold' => true, 'reason' => $data['reason']]);
    }

    public function releaseHold(Seller $seller): JsonResponse
    {
        $seller->update(['payout_hold' => false, 'payout_hold_reason' => null]);
        return response()->json(['payout_hold' => false]);
    }
}
