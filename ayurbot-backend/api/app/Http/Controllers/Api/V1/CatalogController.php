<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

class CatalogController extends Controller
{
    public function medicines(Request $request): JsonResponse
    {
        $filters = $request->validate([
            'query' => ['nullable', 'string', 'max:120'],
            'region' => ['nullable', 'string', 'max:80'],
            'page' => ['nullable', 'integer', 'min:1', 'max:1000000'],
        ]);

        $query = DB::table('medicines')
            ->join('sellers', 'sellers.id', '=', 'medicines.seller_id')
            ->where('medicines.approval_status', 'approved')
            ->where('medicines.seller_approval_status', 'approved')
            ->where('sellers.approval_status', 'approved')
            ->where('medicines.stock_qty', '>', 0);

        if (! app()->environment('local', 'testing')) {
            $query->where('sellers.is_demo', false);
        }

        if (! empty($filters['query'])) {
            $term = '%'.addcslashes($filters['query'], '%_\\').'%';
            $query->where(function ($builder) use ($term): void {
                $builder->where('medicines.name', 'like', $term)
                    ->orWhere('medicines.brand_name', 'like', $term)
                    ->orWhere('medicines.category', 'like', $term)
                    ->orWhere('medicines.description', 'like', $term)
                    ->orWhere('medicines.ingredients', 'like', $term);
            });
        }

        if (! empty($filters['region'])) {
            $query->where('sellers.region', $filters['region']);
        }

        $medicines = $query
            ->select([
                'medicines.id',
                'medicines.name',
                'medicines.brand_name as brand',
                'medicines.category',
                'medicines.description',
                'medicines.ingredients',
                'medicines.price_paise',
                'medicines.stock_qty',
                'medicines.unit_label',
                'medicines.image_url',
                'sellers.id as seller_id',
                'sellers.name as seller_name',
                'sellers.region as seller_region',
            ])
            ->orderBy('medicines.name')
            ->paginate(20)
            ->through(fn (object $medicine): array => [
                'id' => $medicine->id,
                'name' => $medicine->name,
                'brand' => $medicine->brand,
                'category' => $medicine->category,
                'description' => $medicine->description,
                'ingredients' => $medicine->ingredients,
                'price_paise' => (int) $medicine->price_paise,
                'stock_qty' => (int) $medicine->stock_qty,
                'unit_label' => $medicine->unit_label,
                'image_url' => $medicine->image_url,
                'seller' => [
                    'id' => $medicine->seller_id,
                    'name' => $medicine->seller_name,
                    'region' => $medicine->seller_region,
                ],
            ]);

        return response()->json($medicines);
    }

    public function vaidhyas(Request $request): JsonResponse
    {
        $filters = $request->validate([
            'region' => ['nullable', 'string', 'max:80'],
            'language' => ['nullable', 'string', 'max:40'],
            'page' => ['nullable', 'integer', 'min:1', 'max:1000000'],
        ]);

        $query = DB::table('sellers')
            ->leftJoin('practitioner_credentials', 'practitioner_credentials.seller_id', '=', 'sellers.id')
            ->where('sellers.seller_type', 'vaidhya')
            ->where(function ($builder): void {
                $builder->where(function ($verified): void {
                    $verified->where('sellers.is_demo', false)
                        ->where('sellers.approval_status', 'approved')
                        ->where('practitioner_credentials.status', 'approved')
                        ->whereNotNull('practitioner_credentials.reviewed_at')
                        ->whereNotNull('practitioner_credentials.reviewed_by_user_id');
                });
                if (app()->environment('local', 'testing')) {
                    $builder->orWhere('sellers.is_demo', true);
                }
            });

        if (! empty($filters['region'])) {
            $query->where('sellers.region', $filters['region']);
        }
        if (! empty($filters['language'])) {
            $query->whereJsonContains('sellers.consultation_languages', $filters['language']);
        }

        $vaidhyas = $query
            ->select([
                'sellers.id',
                'sellers.name',
                'sellers.specialty',
                'sellers.region',
                'sellers.consultation_languages',
                'sellers.is_demo',
                'practitioner_credentials.status as actual_credential_status',
            ])
            ->orderBy('sellers.name')
            ->paginate(20)
            ->through(function (object $seller): array {
                $isDemo = (bool) $seller->is_demo;

                return [
                    'id' => $seller->id,
                    'name' => $seller->name,
                    'specialty' => $seller->specialty,
                    'region' => $seller->region,
                    'consultation_languages' => json_decode($seller->consultation_languages ?? '[]', true) ?: [],
                    'credential_status' => $isDemo ? 'pending' : $seller->actual_credential_status,
                    'credential_verified' => ! $isDemo,
                    'is_demo' => $isDemo,
                ];
            });

        return response()->json($vaidhyas);
    }
}
