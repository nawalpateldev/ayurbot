<?php

namespace App\Http\Controllers\Api\V1\Seller;

use App\Http\Controllers\Controller;
use App\Models\Seller;
use App\Services\DmraComplianceService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

class SellerMedicineController extends Controller
{
    public function __construct(private readonly DmraComplianceService $dmra) {}

    public function index(Request $request): JsonResponse
    {
        $sellerIds = Seller::where('owner_user_id', $request->user()->id)->pluck('id');
        $query = DB::table('medicines')
            ->join('sellers', 'sellers.id', '=', 'medicines.seller_id')
            ->whereIn('medicines.seller_id', $sellerIds)
            ->select([
                'medicines.id',
                'medicines.seller_id',
                'sellers.name as seller_name',
                'medicines.name',
                'medicines.brand_name',
                'medicines.category',
                'medicines.dosha_suitability',
                'medicines.description',
                'medicines.symptoms',
                'medicines.diseases',
                'medicines.usage_instructions',
                'medicines.ingredients',
                'medicines.dosage',
                'medicines.price_paise',
                'medicines.stock_qty',
                'medicines.unit_label',
                'medicines.approval_status',
                'medicines.seller_approval_status',
                'medicines.moderation_note',
                'medicines.updated_at',
            ]);

        if ($request->query('stock') === 'low') {
            $query->whereBetween('medicines.stock_qty', [1, 5]);
        } elseif ($request->query('stock') === 'out') {
            $query->where('medicines.stock_qty', 0);
        }

        if ($status = $request->query('status')) {
            $query->where('medicines.approval_status', $status);
        }

        return response()->json($query->orderByDesc('medicines.updated_at')->paginate(30));
    }

    public function store(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'seller_id' => ['required', 'integer'],
            'name' => ['required', 'string', 'min:2', 'max:120'],
            'brand_name' => ['nullable', 'string', 'max:120'],
            'category' => ['required', 'in:churna,rasayana,taila,kwatha,vati,asava'],
            'dosha_suitability' => ['required', 'in:vata,pitta,kapha,tridosha'],
            'description' => ['required', 'string', 'min:5', 'max:2000'],
            'symptoms' => ['nullable', 'string', 'max:400'],
            'diseases' => ['nullable', 'string', 'max:400'],
            'usage_instructions' => ['nullable', 'string', 'max:600'],
            'ingredients' => ['nullable', 'string', 'max:300'],
            'dosage' => ['nullable', 'string', 'max:200'],
            'price_paise' => ['required', 'integer', 'min:100', 'max:10000000'],
            'stock_qty' => ['required', 'integer', 'min:0', 'max:100000'],
            'unit_label' => ['required', 'string', 'min:1', 'max:40'],
        ]);

        $report = $this->dmra->evaluateFields([
            'name' => $validated['name'],
            'description' => $validated['description'],
            'symptoms' => $validated['symptoms'] ?? null,
            'diseases' => $validated['diseases'] ?? null,
            'usage_instructions' => $validated['usage_instructions'] ?? null,
        ]);

        if ($report['has_blocking']) {
            return response()->json([
                'error' => ['code' => 'DMRA_VIOLATION', 'issues' => $report['issues']],
                'message' => 'Listing blocked by DMRA 1954 compliance screening. Please replace prohibited cure claims.',
            ], 422);
        }

        $seller = Seller::where('id', $validated['seller_id'])
            ->where('owner_user_id', $request->user()->id)
            ->firstOrFail();

        $id = DB::table('medicines')->insertGetId([
            ...$validated,
            'approval_status' => 'pending',
            'seller_approval_status' => $seller->approval_status,
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        return response()->json([
            'id' => $id,
            'approval_status' => 'pending',
            'dmra_status' => $report['status'],
            'dmra_warnings' => $report['issues'],
        ], 201);
    }

    public function update(Request $request, int $medicine): JsonResponse
    {
        $sellerIds = Seller::where('owner_user_id', $request->user()->id)->pluck('id');
        $existing = DB::table('medicines')
            ->where('id', $medicine)
            ->whereIn('seller_id', $sellerIds)
            ->first();

        abort_unless($existing, 404, 'Medicine not found for this seller.');

        $validated = $request->validate([
            'name' => ['sometimes', 'required', 'string', 'min:2', 'max:120'],
            'brand_name' => ['sometimes', 'nullable', 'string', 'max:120'],
            'category' => ['sometimes', 'required', 'in:churna,rasayana,taila,kwatha,vati,asava'],
            'dosha_suitability' => ['sometimes', 'required', 'in:vata,pitta,kapha,tridosha'],
            'description' => ['sometimes', 'required', 'string', 'min:5', 'max:2000'],
            'symptoms' => ['sometimes', 'nullable', 'string', 'max:400'],
            'diseases' => ['sometimes', 'nullable', 'string', 'max:400'],
            'usage_instructions' => ['sometimes', 'nullable', 'string', 'max:600'],
            'ingredients' => ['sometimes', 'nullable', 'string', 'max:300'],
            'dosage' => ['sometimes', 'nullable', 'string', 'max:200'],
            'price_paise' => ['sometimes', 'required', 'integer', 'min:100', 'max:10000000'],
            'stock_qty' => ['sometimes', 'required', 'integer', 'min:0', 'max:100000'],
            'unit_label' => ['sometimes', 'required', 'string', 'min:1', 'max:40'],
        ]);

        $mergedFields = [
            'name' => $validated['name'] ?? $existing->name,
            'description' => $validated['description'] ?? $existing->description,
            'symptoms' => array_key_exists('symptoms', $validated) ? $validated['symptoms'] : $existing->symptoms,
            'diseases' => array_key_exists('diseases', $validated) ? $validated['diseases'] : $existing->diseases,
            'usage_instructions' => array_key_exists('usage_instructions', $validated) ? $validated['usage_instructions'] : $existing->usage_instructions,
        ];

        $report = $this->dmra->evaluateFields($mergedFields);
        if ($report['has_blocking']) {
            return response()->json([
                'error' => ['code' => 'DMRA_VIOLATION', 'issues' => $report['issues']],
                'message' => 'Listing blocked by DMRA 1954 compliance screening. Please replace prohibited cure claims.',
            ], 422);
        }

        // Edits return to Admin moderation queue and clear stale rejection note.
        DB::table('medicines')
            ->where('id', $medicine)
            ->update([
                ...$validated,
                'approval_status' => 'pending',
                'moderation_note' => null,
                'updated_at' => now(),
            ]);

        return response()->json([
            'id' => $medicine,
            'approval_status' => 'pending',
            'dmra_status' => $report['status'],
            'dmra_warnings' => $report['issues'],
        ]);
    }

    public function destroy(Request $request, int $medicine): JsonResponse
    {
        $sellerIds = Seller::where('owner_user_id', $request->user()->id)->pluck('id');
        $deleted = DB::table('medicines')->where('id', $medicine)->whereIn('seller_id', $sellerIds)->delete();
        abort_if($deleted === 0, 404, 'Medicine not found for this seller.');

        return response()->json(['deleted' => true]);
    }
}
