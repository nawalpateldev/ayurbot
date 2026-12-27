<?php

namespace Database\Seeders;

use App\Models\User;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;
use RuntimeException;

class AyurbotSampleSeeder extends Seeder
{
    public function run(): void
    {
        if (! app()->environment('local', 'testing')) {
            throw new RuntimeException('Sample records may only be seeded in local or testing environments.');
        }

        DB::transaction(function (): void {
            $owner = User::firstOrCreate(
                ['email' => 'ayurbot-demo-owner@example.invalid'],
                [
                    'name' => 'Ayurbot Local Demo Owner',
                    'password' => Str::random(64),
                    'role' => 'seller',
                ],
            );

            $medicineSellerId = $this->upsertSeller(
                (int) $owner->id,
                'Ayurbot Demo Seller (LOCAL ONLY)',
                [
                    'seller_type' => 'organization',
                    'specialty' => 'Local demo catalog only',
                    'region' => 'Kerala',
                    'license_number' => 'DEMO-NOT-A-REAL-LICENSE',
                    'approval_status' => 'approved',
                    'payout_hold' => false,
                    'is_demo' => true,
                ],
            );

            $this->seedMedicines($medicineSellerId);

            $vaidhyaId = $this->upsertSeller(
                (int) $owner->id,
                'DEMO - Sample Vaidya (NOT VERIFIED)',
                [
                    'seller_type' => 'vaidhya',
                    'specialty' => 'Demo profile only',
                    'region' => 'Kerala',
                    'license_number' => 'DEMO-NOT-A-LICENSE',
                    'bio' => 'Local demo profile only. This is not a real practitioner and has not submitted credentials.',
                    'approval_status' => 'pending',
                    'consultation_languages' => json_encode(['Malayalam', 'English']),
                    'payout_hold' => false,
                    'is_demo' => true,
                ],
            );

            $now = now();
            DB::table('practitioner_credentials')->updateOrInsert(
                ['seller_id' => $vaidhyaId],
                [
                    'credential_type' => 'Demo only - no credentials supplied',
                    'credential_reference_encrypted' => null,
                    'status' => 'pending',
                    'submitted_by_user_id' => null,
                    'reviewed_by_user_id' => null,
                    'reviewed_at' => null,
                    'reviewer_note' => null,
                    'created_at' => $now,
                    'updated_at' => $now,
                ],
            );
        });
    }

    private function upsertSeller(int $ownerId, string $name, array $attributes): int
    {
        $now = now();
        $seller = DB::table('sellers')
            ->where('owner_user_id', $ownerId)
            ->where('name', $name)
            ->first();

        if ($seller !== null) {
            DB::table('sellers')->where('id', $seller->id)->update([
                ...$attributes,
                'updated_at' => $now,
            ]);

            return (int) $seller->id;
        }

        return DB::table('sellers')->insertGetId([
            ...$attributes,
            'owner_user_id' => $ownerId,
            'name' => $name,
            'created_at' => $now,
            'updated_at' => $now,
        ]);
    }

    private function seedMedicines(int $sellerId): void
    {
        $now = now();
        $products = [
            [
                'name' => 'DEMO - Regional Herbal Churna',
                'category' => 'churna',
                'price_paise' => 12900,
                'stock_qty' => 8,
                'unit_label' => '100 g',
            ],
            [
                'name' => 'DEMO - Regional Herbal Taila',
                'category' => 'taila',
                'price_paise' => 18900,
                'stock_qty' => 5,
                'unit_label' => '100 ml',
            ],
        ];

        foreach ($products as $product) {
            DB::table('medicines')->updateOrInsert(
                ['seller_id' => $sellerId, 'name' => $product['name']],
                [
                    ...$product,
                    'brand_name' => 'Ayurbot Demo',
                    'dosha_suitability' => 'tridosha',
                    'description' => 'Local development sample only. Not a real product, not for sale, and makes no treatment claims.',
                    'ingredients' => 'Demo data only; ingredients are not specified.',
                    'image_url' => null,
                    'approval_status' => 'approved',
                    'seller_approval_status' => 'approved',
                    'updated_at' => $now,
                    'created_at' => $now,
                ],
            );
        }
    }
}
