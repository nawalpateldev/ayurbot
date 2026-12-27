<?php

namespace Tests\Feature;

use App\Models\User;
use Database\Seeders\AyurbotSampleSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Schema;
use Tests\TestCase;

class MarketplacePilotTest extends TestCase
{
    use RefreshDatabase;

    public function test_sample_seeder_is_idempotent_and_marks_demo_vaidhya_unverified(): void
    {
        $this->seed(AyurbotSampleSeeder::class);
        $this->seed(AyurbotSampleSeeder::class);

        $this->assertDatabaseCount('users', 1);
        $this->assertDatabaseCount('sellers', 2);
        $this->assertDatabaseCount('medicines', 2);

        $this->getJson('/api/v1/catalog/medicines')
            ->assertOk()
            ->assertJsonCount(2, 'data')
            ->assertJsonPath('data.0.brand', 'Ayurbot Demo')
            ->assertJsonPath('data.0.seller.name', 'Ayurbot Demo Seller (LOCAL ONLY)');

        $demoDirectory = $this->getJson('/api/v1/catalog/vaidhyas')
            ->assertOk()
            ->assertJsonCount(1, 'data')
            ->assertJsonPath('data.0.is_demo', true)
            ->assertJsonPath('data.0.credential_status', 'pending')
            ->assertJsonPath('data.0.credential_verified', false);

        $this->postJson('/api/v1/consultation-requests', $this->appointmentPayload(
            (int) $demoDirectory->json('data.0.id'),
        ))->assertUnprocessable()->assertJsonValidationErrors('vaidhya_id');
    }

    public function test_demo_profiles_are_hidden_outside_local_and_testing(): void
    {
        $this->seed(AyurbotSampleSeeder::class);
        $environment = $this->app['env'];
        $this->app['env'] = 'production';

        try {
            $this->getJson('/api/v1/catalog/medicines')
                ->assertOk()
                ->assertJsonCount(0, 'data');
            $this->getJson('/api/v1/catalog/vaidhyas')
                ->assertOk()
                ->assertJsonCount(0, 'data');
        } finally {
            $this->app['env'] = $environment;
        }
    }

    public function test_medicine_catalog_requires_both_medicine_and_seller_approval_and_stock(): void
    {
        $approvedSeller = $this->seller();
        $unapprovedSeller = $this->seller(approval: 'pending');

        $visible = $this->medicine($approvedSeller, approval: 'approved', sellerApproval: 'approved');
        $this->medicine($approvedSeller, approval: 'pending', sellerApproval: 'approved');
        $this->medicine($approvedSeller, approval: 'approved', sellerApproval: 'pending');
        $this->medicine($unapprovedSeller, approval: 'approved', sellerApproval: 'approved');
        $this->medicine($approvedSeller, approval: 'approved', sellerApproval: 'approved', stock: 0);

        $response = $this->getJson('/api/v1/catalog/medicines?region=Jaipur%2C%20Rajasthan');

        $response->assertOk()
            ->assertJsonPath('data.0.id', $visible)
            ->assertJsonPath('data.0.seller.name', 'Vaidya A')
            ->assertJsonPath('data.0.seller.region', 'Jaipur, Rajasthan')
            ->assertJsonCount(1, 'data');
    }

    public function test_vaidhya_directory_requires_an_approved_and_explicitly_reviewed_credential(): void
    {
        $reviewer = $this->user('admin');
        $verified = $this->seller(type: 'vaidhya');
        $pending = $this->seller(type: 'vaidhya');
        $notReviewed = $this->seller(type: 'vaidhya');
        $wrongType = $this->seller(type: 'organization');

        $this->credential($verified, $reviewer->id, 'approved', reviewedAt: now());
        $this->credential($pending, $reviewer->id, 'pending');
        $this->credential($notReviewed, $reviewer->id, 'approved', reviewedAt: null);
        $this->credential($wrongType, $reviewer->id, 'approved', reviewedAt: now());

        $this->getJson('/api/v1/catalog/vaidhyas?region=Jaipur%2C%20Rajasthan&language=Hindi')
            ->assertOk()
            ->assertJsonCount(1, 'data')
            ->assertJsonPath('data.0.id', $verified)
            ->assertJsonPath('data.0.credential_status', 'approved')
            ->assertJsonPath('data.0.credential_verified', true)
            ->assertJsonPath('data.0.is_demo', false)
            ->assertJsonPath('data.0.consultation_languages.0', 'Hindi');
    }

    public function test_valid_appointment_request_is_stored_as_pending_with_consent(): void
    {
        $vaidhya = $this->seller(type: 'vaidhya');
        $this->credential($vaidhya, $this->user('admin')->id, 'approved', reviewedAt: now());

        $response = $this->postJson('/api/v1/consultation-requests', [
            'vaidhya_id' => $vaidhya,
            'full_name' => 'Ananya Rao',
            'phone' => '+919876543210',
            'preferred_language' => 'Hindi',
            'preferred_time' => now()->addDay()->toISOString(),
            'consent' => true,
        ]);

        $response->assertCreated()->assertJsonPath('status', 'pending');
        $this->assertDatabaseHas('consultation_requests', [
            'id' => $response->json('id'),
            'vaidhya_id' => $vaidhya,
            'status' => 'pending',
            'consent' => 1,
        ]);
        $this->assertFalse(Schema::hasColumn('consultation_requests', 'symptoms'));
    }

    public function test_appointment_request_rejects_missing_or_false_consent(): void
    {
        $vaidhya = $this->verifiedVaidhya();
        $payload = $this->appointmentPayload($vaidhya);

        $missing = $payload;
        unset($missing['consent']);
        $this->postJson('/api/v1/consultation-requests', $missing)
            ->assertUnprocessable()
            ->assertJsonValidationErrors('consent');

        $payload['consent'] = false;
        $this->postJson('/api/v1/consultation-requests', $payload)
            ->assertUnprocessable()
            ->assertJsonValidationErrors('consent');
    }

    public function test_appointment_request_does_not_accept_symptom_or_history_data(): void
    {
        $this->postJson('/api/v1/consultation-requests', [
            ...$this->appointmentPayload($this->verifiedVaidhya()),
            'symptoms' => 'not collected',
        ])->assertUnprocessable()->assertJsonValidationErrors('symptoms');
    }

    public function test_appointment_request_rejects_nonexistent_or_unverified_vaidhya(): void
    {
        $this->postJson('/api/v1/consultation-requests', $this->appointmentPayload(99999))
            ->assertUnprocessable()
            ->assertJsonValidationErrors('vaidhya_id');

        $unverified = $this->seller(type: 'vaidhya');
        $this->credential($unverified, $this->user('admin')->id, 'pending');
        $this->postJson('/api/v1/consultation-requests', $this->appointmentPayload($unverified))
            ->assertUnprocessable()
            ->assertJsonValidationErrors('vaidhya_id');
    }

    public function test_admin_review_is_audited_and_requires_a_distinct_reviewer(): void
    {
        $submitter = $this->user('admin');
        $reviewer = $this->user('super_admin');
        $seller = $this->seller(type: 'vaidhya');
        $url = "/api/v1/admin/vaidhyas/{$seller}/credential";

        $this->actingAs($submitter)
            ->putJson($url, [
                'credential_type' => 'State practitioner registration',
                'credential_reference' => 'REG-PRIVATE-123',
            ])
            ->assertAccepted()
            ->assertJsonPath('credential_status', 'pending');

        $this->actingAs($submitter)
            ->patchJson($url.'/review', ['status' => 'approved'])
            ->assertConflict();

        $this->actingAs($reviewer)
            ->patchJson($url.'/review', ['status' => 'approved'])
            ->assertOk()
            ->assertJsonPath('credential_status', 'approved');

        $this->assertDatabaseHas('practitioner_credentials', [
            'seller_id' => $seller,
            'status' => 'approved',
            'reviewed_by_user_id' => $reviewer->id,
        ]);
        $this->assertDatabaseHas('audit_logs', ['action' => 'practitioner_credential.reviewed']);
        $credential = DB::table('practitioner_credentials')->where('seller_id', $seller)->first();
        $this->assertNotSame('REG-PRIVATE-123', $credential->credential_reference_encrypted);
    }

    private function user(string $role = 'customer'): User
    {
        return User::create([
            'name' => 'Test '.$role,
            'email' => uniqid($role.'-', true).'@example.test',
            'password' => 'testing-password',
            'role' => $role,
        ]);
    }

    private function seller(
        string $type = 'vaidhya',
        string $approval = 'approved',
    ): int {
        return DB::table('sellers')->insertGetId([
            'owner_user_id' => $this->user()->id,
            'name' => 'Vaidya A',
            'seller_type' => $type,
            'specialty' => 'Ayurveda',
            'region' => 'Jaipur, Rajasthan',
            'license_number' => 'LIC-12345',
            'approval_status' => $approval,
            'consultation_languages' => json_encode(['Hindi', 'English']),
            'payout_hold' => false,
            'created_at' => now(),
            'updated_at' => now(),
        ]);
    }

    private function medicine(
        int $seller,
        string $approval,
        string $sellerApproval,
        int $stock = 8,
    ): int {
        return DB::table('medicines')->insertGetId([
            'seller_id' => $seller,
            'name' => 'Herbal Churna',
            'brand_name' => 'Ayur Brand',
            'category' => 'churna',
            'dosha_suitability' => 'tridosha',
            'description' => 'Classical herbal preparation.',
            'ingredients' => 'Herbs',
            'price_paise' => 12500,
            'stock_qty' => $stock,
            'unit_label' => '100 g',
            'approval_status' => $approval,
            'seller_approval_status' => $sellerApproval,
            'created_at' => now(),
            'updated_at' => now(),
        ]);
    }

    private function credential(int $seller, int $reviewer, string $status, mixed $reviewedAt = null): void
    {
        DB::table('practitioner_credentials')->insert([
            'seller_id' => $seller,
            'credential_type' => 'State registration',
            'credential_reference_encrypted' => 'private-reference',
            'status' => $status,
            'submitted_by_user_id' => null,
            'reviewed_by_user_id' => $reviewedAt ? $reviewer : null,
            'reviewed_at' => $reviewedAt,
            'created_at' => now(),
            'updated_at' => now(),
        ]);
    }

    private function verifiedVaidhya(): int
    {
        $seller = $this->seller(type: 'vaidhya');
        $this->credential($seller, $this->user('admin')->id, 'approved', reviewedAt: now());

        return $seller;
    }

    private function appointmentPayload(int $vaidhya): array
    {
        return [
            'vaidhya_id' => $vaidhya,
            'full_name' => 'Ananya Rao',
            'phone' => '+919876543210',
            'preferred_language' => 'Hindi',
            'preferred_time' => now()->addDay()->toISOString(),
            'consent' => true,
        ];
    }
}
