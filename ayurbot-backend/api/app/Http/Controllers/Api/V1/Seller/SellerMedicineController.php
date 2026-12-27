<?php

namespace App\Http\Controllers\Api\V1\Seller;

use App\Http\Controllers\Controller;
use App\Models\Seller;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class SellerMedicineController extends Controller
{
    public function index(Request $request): JsonResponse
    {
        $sellerIds = Seller::where('owner_user_id', $request->user()->id)->pluck('id');
        $query = \DB::table('medicines')->whereIn('seller_id', $sellerIds);

        if ($request->query('stock') === 'low') {
            $query->whereBetween('stock_qty', [1, 5]);
        } elseif ($request->query('stock') === 'out') {
            $query->where('stock_qty', 0);
        }

        if ($status = $request->query('status')) {
            $query->where('approval_status', $status);
        }

        return response()->json($query->orderByDesc('updated_at')->paginate(25));
    }

    public function store(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'seller_id' => ['required', 'integer'],
            'name' => ['required', 'string', 'min:2', 'max:120'],
            'brand_name' => ['nullable', 'string', 'max:120'],
            'category' => ['required', 'in:churna,rasayana,taila,kwatha,vati,asava'],
            'dosha_suitability' => ['required', 'in:vata,pitta,kapha,tridosha'],
            'description' => ['required', 'string', 'min:5'],
            'price_paise' => ['required', 'integer', 'min:100', 'max:10000000'],
            'stock_qty' => ['required', 'integer', 'min:0', 'max:100000'],
            'unit_label' => ['required', 'string', 'max:40'],
        ]);

        $seller = Seller::where('id', $validated['seller_id'])
            ->where('owner_user_id', $request->user()->id)
            ->firstOrFail();

        $id = \DB::table('medicines')->insertGetId([
            ...$validated,
            'approval_status' => 'pending',
            'seller_approval_status' => $seller->approval_status,
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        return response()->json(['id' => $id, 'approval_status' => 'pending'], 201);
    }

    public function update(Request $request, int $medicine): JsonResponse
    {
        $sellerIds = Seller::where('owner_user_id', $request->user()->id)->pluck('id');
        $updated = \DB::table('medicines')
            ->where('id', $medicine)
            ->whereIn('seller_id', $sellerIds)
            ->update([
                'stock_qty' => $request->integer('stock_qty', 0),
                'approval_status' => 'pending', // Edits return to Admin moderation queue
                'updated_at' => now(),
            ]);

        abort_if($updated === 0, 404, 'Medicine not found for this seller.');
        return response()->json(['approval_status' => 'pending']);
    }

    public function destroy(Request $request, int $medicine): JsonResponse
    {
        $sellerIds = Seller::where('owner_user_id', $request->user()->id)->pluck('id');
        \DB::table('medicines')->where('id', $medicine)->whereIn('seller_id', $sellerIds)->delete();
        return response()->json(['deleted' => true]);
    }
}
