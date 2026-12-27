<?php

namespace App\Http\Controllers\Api\V1\Seller;

use App\Http\Controllers\Controller;
use App\Models\Seller;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Validation\Rule;

class SellerClinicController extends Controller
{
    public function index(Request $request): JsonResponse
    {
        $sellers = Seller::where('owner_user_id', $request->user()->id)
            ->orderByDesc('id')
            ->get()
            ->map(fn (Seller $seller) => $this->presentSeller($seller));

        return response()->json(['data' => $sellers]);
    }

    public function store(Request $request): JsonResponse
    {
        $data = $request->validate([
            'name' => ['required', 'string', 'min:2', 'max:120'],
            'seller_type' => ['required', Rule::in(['vaidhya', 'organization', 'manufacturer'])],
            'specialty' => ['required', 'string', 'min:2', 'max:120'],
            'region' => ['required', 'string', 'min:2', 'max:80'],
            'license_number' => ['required', 'string', 'min:2', 'max:60'],
            'bio' => ['nullable', 'string', 'max:1000'],
            'consultation_languages' => ['nullable', 'array', 'max:6'],
            'consultation_languages.*' => ['string', 'min:2', 'max:40'],
        ]);

        $seller = Seller::create([
            'owner_user_id' => $request->user()->id,
            'name' => trim($data['name']),
            'seller_type' => $data['seller_type'],
            'specialty' => trim($data['specialty']),
            'region' => trim($data['region']),
            'license_number' => trim($data['license_number']),
            'bio' => isset($data['bio']) ? trim($data['bio']) : null,
            'approval_status' => 'pending',
            'payout_hold' => false,
        ]);

        if (! empty($data['consultation_languages'])) {
            DB::table('sellers')
                ->where('id', $seller->id)
                ->update(['consultation_languages' => json_encode(array_values($data['consultation_languages']))]);
        }

        return response()->json(['data' => $this->presentSeller($seller->fresh())], 201);
    }

    public function update(Request $request, int $seller): JsonResponse
    {
        $record = Seller::where('id', $seller)
            ->where('owner_user_id', $request->user()->id)
            ->firstOrFail();

        $data = $request->validate([
            'name' => ['required', 'string', 'min:2', 'max:120'],
            'specialty' => ['required', 'string', 'min:2', 'max:120'],
            'region' => ['required', 'string', 'min:2', 'max:80'],
            'license_number' => ['required', 'string', 'min:2', 'max:60'],
            'bio' => ['nullable', 'string', 'max:1000'],
            'consultation_languages' => ['nullable', 'array', 'max:6'],
            'consultation_languages.*' => ['string', 'min:2', 'max:40'],
        ]);

        DB::transaction(function () use ($record, $data): void {
            $record->update([
                'name' => trim($data['name']),
                'specialty' => trim($data['specialty']),
                'region' => trim($data['region']),
                'license_number' => trim($data['license_number']),
                'bio' => isset($data['bio']) ? trim($data['bio']) : null,
                'approval_status' => 'pending',
                'moderation_note' => null,
            ]);

            if (array_key_exists('consultation_languages', $data)) {
                DB::table('sellers')
                    ->where('id', $record->id)
                    ->update([
                        'consultation_languages' => $data['consultation_languages']
                            ? json_encode(array_values($data['consultation_languages']))
                            : null,
                    ]);
            }

            DB::table('medicines')
                ->where('seller_id', $record->id)
                ->update(['seller_approval_status' => 'pending', 'updated_at' => now()]);
        });

        return response()->json(['data' => $this->presentSeller($record->fresh())]);
    }

    public function consultations(Request $request): JsonResponse
    {
        $sellerIds = Seller::where('owner_user_id', $request->user()->id)->pluck('id');
        $query = DB::table('consultation_requests')
            ->join('sellers', 'sellers.id', '=', 'consultation_requests.vaidhya_id')
            ->whereIn('consultation_requests.vaidhya_id', $sellerIds)
            ->select([
                'consultation_requests.id',
                'consultation_requests.vaidhya_id',
                'sellers.name as vaidhya_name',
                'consultation_requests.full_name',
                'consultation_requests.phone',
                'consultation_requests.preferred_language',
                'consultation_requests.preferred_time',
                'consultation_requests.consent',
                'consultation_requests.consented_at',
                'consultation_requests.status',
                'consultation_requests.created_at',
            ]);

        if ($status = $request->query('status')) {
            $query->where('consultation_requests.status', $status);
        }

        return response()->json($query->orderByDesc('consultation_requests.id')->paginate(25));
    }

    public function updateConsultationStatus(Request $request, int $consultationRequest): JsonResponse
    {
        $data = $request->validate([
            'status' => ['required', Rule::in(['accepted', 'declined'])],
        ]);

        $sellerIds = Seller::where('owner_user_id', $request->user()->id)->pluck('id');
        $existing = DB::table('consultation_requests')
            ->where('id', $consultationRequest)
            ->whereIn('vaidhya_id', $sellerIds)
            ->first();

        abort_unless($existing, 404, 'Consultation request not found for this seller.');
        abort_if($existing->status !== 'pending', 409, 'Only pending consultation requests can be updated.');

        DB::table('consultation_requests')
            ->where('id', $consultationRequest)
            ->update([
                'status' => $data['status'],
                'updated_at' => now(),
            ]);

        return response()->json([
            'id' => $consultationRequest,
            'status' => $data['status'],
        ]);
    }

    /**
     * @return array<string, mixed>
     */
    private function presentSeller(Seller $seller): array
    {
        $rawLangs = DB::table('sellers')->where('id', $seller->id)->value('consultation_languages');
        $decodedLangs = is_string($rawLangs) ? json_decode($rawLangs, true) : null;

        return [
            'id' => $seller->id,
            'name' => $seller->name,
            'seller_type' => $seller->seller_type,
            'specialty' => $seller->specialty,
            'region' => $seller->region,
            'license_number' => $seller->license_number,
            'bio' => $seller->bio,
            'consultation_languages' => is_array($decodedLangs) ? $decodedLangs : [],
            'approval_status' => $seller->approval_status,
            'moderation_note' => $seller->moderation_note,
            'payout_hold' => (bool) $seller->payout_hold,
            'payout_hold_reason' => $seller->payout_hold_reason,
            'bank_last4' => $seller->bank_last4,
            'is_demo' => (bool) ($seller->is_demo ?? false),
            'updated_at' => $seller->updated_at?->toISOString(),
        ];
    }
}
