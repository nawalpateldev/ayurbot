<?php

namespace App\Http\Controllers\Api\V1\Admin;

use App\Http\Controllers\Controller;
use App\Models\Seller;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Validation\Rule;

class AdminModerationController extends Controller
{
    public function overview(): JsonResponse
    {
        $sellerBalances = Seller::withSum('ledgerEntries as balance_paise', 'amount_paise')->get();
        $totalPayable = $sellerBalances->sum(fn (Seller $s) => max(0, (int) ($s->balance_paise ?? 0)));
        $totalRecoverable = $sellerBalances->sum(fn (Seller $s) => min(0, (int) ($s->balance_paise ?? 0)));

        return response()->json([
            'sellers_pending' => DB::table('sellers')->where('approval_status', 'pending')->count(),
            'sellers_approved' => DB::table('sellers')->where('approval_status', 'approved')->count(),
            'medicines_pending' => DB::table('medicines')->where('approval_status', 'pending')->count(),
            'medicines_approved' => DB::table('medicines')->where('approval_status', 'approved')->count(),
            'credentials_pending' => DB::table('practitioner_credentials')->where('status', 'pending')->count(),
            'consultations_pending' => DB::table('consultation_requests')->where('status', 'pending')->count(),
            'payout_holds_active' => DB::table('sellers')->where('payout_hold', true)->count(),
            'total_payable_paise' => $totalPayable,
            'total_recoverable_paise' => $totalRecoverable,
            'audit_events_count' => DB::table('audit_logs')->count(),
        ]);
    }

    public function sellers(Request $request): JsonResponse
    {
        $query = DB::table('sellers')
            ->join('users', 'users.id', '=', 'sellers.owner_user_id')
            ->select([
                'sellers.id',
                'sellers.name',
                'sellers.seller_type',
                'sellers.specialty',
                'sellers.region',
                'sellers.license_number',
                'sellers.bio',
                'sellers.approval_status',
                'sellers.moderation_note',
                'sellers.payout_hold',
                'sellers.payout_hold_reason',
                'sellers.is_demo',
                'sellers.created_at',
                'sellers.updated_at',
                'users.name as owner_name',
                'users.email as owner_email',
            ]);

        if ($status = $request->query('status')) {
            $query->where('sellers.approval_status', $status);
        }

        if ($type = $request->query('seller_type')) {
            $query->where('sellers.seller_type', $type);
        }

        return response()->json($query->orderByDesc('sellers.id')->paginate(30));
    }

    public function moderateSeller(Request $request, int $seller): JsonResponse
    {
        $data = $request->validate([
            'approval_status' => ['required', Rule::in(['approved', 'rejected', 'suspended'])],
            'moderation_note' => [
                'nullable',
                'string',
                'max:400',
                Rule::requiredIf(fn () => in_array($request->input('approval_status'), ['rejected', 'suspended'], true)),
            ],
        ]);

        $record = Seller::findOrFail($seller);
        $beforeStatus = $record->approval_status;
        $note = isset($data['moderation_note']) ? trim($data['moderation_note']) : null;

        DB::transaction(function () use ($request, $record, $beforeStatus, $data, $note): void {
            $record->update([
                'approval_status' => $data['approval_status'],
                'moderation_note' => $note !== '' ? $note : null,
            ]);

            DB::table('medicines')
                ->where('seller_id', $record->id)
                ->update([
                    'seller_approval_status' => $data['approval_status'],
                    'updated_at' => now(),
                ]);

            $this->writeAudit(
                $request,
                'seller.moderated',
                'seller',
                $record->id,
                ['approval_status' => $beforeStatus],
                ['approval_status' => $data['approval_status']],
                $note
            );
        });

        return response()->json([
            'id' => $record->id,
            'approval_status' => $data['approval_status'],
            'moderation_note' => $note !== '' ? $note : null,
        ]);
    }

    public function medicines(Request $request): JsonResponse
    {
        $query = DB::table('medicines')
            ->join('sellers', 'sellers.id', '=', 'medicines.seller_id')
            ->select([
                'medicines.id',
                'medicines.seller_id',
                'sellers.name as seller_name',
                'sellers.region as seller_region',
                'medicines.name',
                'medicines.brand_name',
                'medicines.category',
                'medicines.dosha_suitability',
                'medicines.description',
                'medicines.symptoms',
                'medicines.diseases',
                'medicines.usage_instructions',
                'medicines.price_paise',
                'medicines.stock_qty',
                'medicines.unit_label',
                'medicines.approval_status',
                'medicines.seller_approval_status',
                'medicines.moderation_note',
                'medicines.updated_at',
            ]);

        if ($status = $request->query('status')) {
            $query->where('medicines.approval_status', $status);
        }

        if ($stock = $request->query('stock')) {
            if ($stock === 'low') {
                $query->whereBetween('medicines.stock_qty', [1, 5]);
            } elseif ($stock === 'out') {
                $query->where('medicines.stock_qty', 0);
            }
        }

        return response()->json($query->orderByDesc('medicines.id')->paginate(30));
    }

    public function moderateMedicine(Request $request, int $medicine): JsonResponse
    {
        $data = $request->validate([
            'approval_status' => ['required', Rule::in(['approved', 'rejected'])],
            'moderation_note' => [
                'nullable',
                'string',
                'max:400',
                Rule::requiredIf(fn () => $request->input('approval_status') === 'rejected'),
            ],
        ]);

        $record = DB::table('medicines')->where('id', $medicine)->first();
        abort_unless($record, 404, 'Medicine not found.');

        $note = isset($data['moderation_note']) ? trim($data['moderation_note']) : null;

        DB::transaction(function () use ($request, $medicine, $record, $data, $note): void {
            DB::table('medicines')
                ->where('id', $medicine)
                ->update([
                    'approval_status' => $data['approval_status'],
                    'moderation_note' => $note !== '' ? $note : null,
                    'updated_at' => now(),
                ]);

            $this->writeAudit(
                $request,
                'medicine.moderated',
                'medicine',
                $medicine,
                ['approval_status' => $record->approval_status],
                ['approval_status' => $data['approval_status']],
                $note
            );
        });

        return response()->json([
            'id' => $medicine,
            'approval_status' => $data['approval_status'],
            'moderation_note' => $note !== '' ? $note : null,
        ]);
    }

    public function credentials(): JsonResponse
    {
        // Never expose credential_reference_encrypted in list responses.
        $rows = DB::table('sellers')
            ->leftJoin('practitioner_credentials', 'practitioner_credentials.seller_id', '=', 'sellers.id')
            ->where('sellers.seller_type', 'vaidhya')
            ->select([
                'sellers.id as seller_id',
                'sellers.name as seller_name',
                'sellers.region',
                'sellers.approval_status as seller_approval_status',
                'sellers.is_demo',
                'practitioner_credentials.credential_type',
                'practitioner_credentials.status as credential_status',
                'practitioner_credentials.submitted_by_user_id',
                'practitioner_credentials.reviewed_by_user_id',
                'practitioner_credentials.reviewed_at',
                'practitioner_credentials.reviewer_note',
            ])
            ->orderByDesc('sellers.id')
            ->get();

        return response()->json(['data' => $rows]);
    }

    public function auditLogs(Request $request): JsonResponse
    {
        $query = DB::table('audit_logs')
            ->leftJoin('users', 'users.id', '=', 'audit_logs.actor_user_id')
            ->select([
                'audit_logs.id',
                'audit_logs.actor_user_id',
                'users.name as actor_name',
                'users.email as actor_email',
                'audit_logs.actor_role',
                'audit_logs.action',
                'audit_logs.target_type',
                'audit_logs.target_id',
                'audit_logs.before_json',
                'audit_logs.after_json',
                'audit_logs.reason_note',
                'audit_logs.created_at',
            ]);

        if ($action = $request->query('action')) {
            $query->where('audit_logs.action', 'like', $action.'%');
        }

        return response()->json($query->orderByDesc('audit_logs.id')->paginate(40));
    }

    /**
     * @param  array<string, mixed>|null  $before
     * @param  array<string, mixed>  $after
     */
    private function writeAudit(
        Request $request,
        string $action,
        string $targetType,
        int $targetId,
        ?array $before,
        array $after,
        ?string $reason
    ): void {
        DB::table('audit_logs')->insert([
            'actor_user_id' => $request->user()->id,
            'actor_role' => $request->user()->role,
            'action' => $action,
            'target_type' => $targetType,
            'target_id' => $targetId,
            'before_json' => $before === null ? null : json_encode($before),
            'after_json' => json_encode($after),
            'reason_note' => $reason !== '' ? $reason : null,
            'ip_address' => $request->ip(),
            'created_at' => now(),
        ]);
    }
}
