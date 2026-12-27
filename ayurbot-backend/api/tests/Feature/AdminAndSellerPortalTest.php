<?php

namespace Tests\Feature;

use App\Models\Seller;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;
use Tests\TestCase;

class AdminAndSellerPortalTest extends TestCase
{
    use RefreshDatabase;

    public function test_portal_login_returns_sanctum_token_and_rejects_customers(): void
    {
        User::create([
            'name' => 'Seller User',
            'email' => 'seller@ayurbot.in',
            'password' => Hash::make('StrongPass#123'),
            'role' => 'seller',
        ]);
        User::create([
            'name' => 'Buyer User',
            'email' => 'buyer@ayurbot.in',
            'password' => Hash::make('StrongPass#123'),
            'role' => 'customer',
        ]);

        $this->postJson('/api/v1/auth/login', [
            'email' => 'seller@ayurbot.in',
            'password' => 'wrong',
        ])->assertUnauthorized();

        $this->postJson('/api/v1/auth/login', [
            'email' => 'buyer@ayurbot.in',
            'password' => 'StrongPass#123',
        ])->assertForbidden();

        $login = $this->postJson('/api/v1/auth/login', [
            'email' => 'seller@ayurbot.in',
            'password' => 'StrongPass#123',
        ])->assertOk()->assertJsonPath('user.role', 'seller');

        $token = $login->json('token');
        $this->withToken($token)->getJson('/api/v1/me')->assertOk()->assertJsonPath('user.email', 'seller@ayurbot.in');
        $this->withToken($token)->postJson('/api/v1/auth/logout')->assertOk();
    }

    public function test_seller_medicine_blocks_prohibited_dmra_claims_and_admin_moderation_syncs_status(): void
    {
        $sellerUser = User::create([
            'name' => 'Vaidya Owner',
            'email' => 'vaidya@ayurbot.in',
            'password' => Hash::make('StrongPass#123'),
            'role' => 'seller',
        ]);
        $admin = User::create([
            'name' => 'Admin One',
            'email' => 'admin@ayurbot.in',
            'password' => Hash::make('StrongPass#123'),
            'role' => 'admin',
        ]);

        $clinicRes = $this->actingAs($sellerUser, 'sanctum')->postJson('/api/v1/seller/clinics', [
            'name' => 'Charaka Clinic',
            'seller_type' => 'vaidhya',
            'specialty' => 'Digestive Care',
            'region' => 'Pune, Maharashtra',
            'license_number' => 'AYUSH-MH-901',
        ])->assertCreated()->assertJsonPath('data.approval_status', 'pending');

        $sellerId = (int) $clinicRes->json('data.id');

        $this->actingAs($sellerUser, 'sanctum')->postJson('/api/v1/seller/medicines', [
            'seller_id' => $sellerId,
            'name' => 'Sugar Fix',
            'category' => 'churna',
            'dosha_suitability' => 'kapha',
            'description' => 'Guaranteed cure that cures diabetes forever.',
            'price_paise' => 45000,
            'stock_qty' => 10,
            'unit_label' => '100g',
        ])->assertUnprocessable()->assertJsonPath('error.code', 'DMRA_VIOLATION');

        $medRes = $this->actingAs($sellerUser, 'sanctum')->postJson('/api/v1/seller/medicines', [
            'seller_id' => $sellerId,
            'name' => 'Triphala Churna',
            'category' => 'churna',
            'dosha_suitability' => 'tridosha',
            'description' => 'Traditionally supports balanced digestion and daily wellness.',
            'price_paise' => 29000,
            'stock_qty' => 15,
            'unit_label' => '100g',
        ])->assertCreated()->assertJsonPath('approval_status', 'pending');

        $medId = (int) $medRes->json('id');

        // Seller cannot access admin moderation endpoints
        $this->actingAs($sellerUser, 'sanctum')->getJson('/api/v1/admin/sellers')->assertForbidden();

        // Admin approves seller -> syncs medicines.seller_approval_status
        $this->actingAs($admin, 'sanctum')->patchJson("/api/v1/admin/sellers/{$sellerId}/moderate", [
            'approval_status' => 'approved',
        ])->assertOk();

        $this->assertDatabaseHas('medicines', [
            'id' => $medId,
            'seller_approval_status' => 'approved',
        ]);

        // Rejection requires moderation_note
        $this->actingAs($admin, 'sanctum')->patchJson("/api/v1/admin/medicines/{$medId}/moderate", [
            'approval_status' => 'rejected',
        ])->assertUnprocessable();

        $this->actingAs($admin, 'sanctum')->patchJson("/api/v1/admin/medicines/{$medId}/moderate", [
            'approval_status' => 'approved',
        ])->assertOk();

        $this->assertDatabaseHas('audit_logs', ['action' => 'seller.moderated', 'target_id' => $sellerId]);
        $this->assertDatabaseHas('audit_logs', ['action' => 'medicine.moderated', 'target_id' => $medId]);
    }

    public function test_finance_admin_adjustment_hold_and_idempotent_payout_record_audit_logs(): void
    {
        $owner = User::create([
            'name' => 'Seller Two',
            'email' => 's2@ayurbot.in',
            'password' => Hash::make('StrongPass#123'),
            'role' => 'seller',
        ]);
        $financeAdmin = User::create([
            'name' => 'Finance Admin',
            'email' => 'finance@ayurbot.in',
            'password' => Hash::make('StrongPass#123'),
            'role' => 'finance_admin',
        ]);

        $seller = Seller::create([
            'owner_user_id' => $owner->id,
            'name' => 'Kerala Herbs',
            'seller_type' => 'manufacturer',
            'specialty' => 'Rasayana',
            'region' => 'Kochi, Kerala',
            'license_number' => 'AYUSH-KL-200',
            'approval_status' => 'approved',
            'payout_hold' => false,
        ]);

        // Finance admin cannot moderate sellers
        $this->actingAs($financeAdmin, 'sanctum')
            ->patchJson("/api/v1/admin/sellers/{$seller->id}/moderate", ['approval_status' => 'suspended', 'moderation_note' => 'Nope'])
            ->assertForbidden();

        // Credit ₹1000
        $this->actingAs($financeAdmin, 'sanctum')->postJson("/api/v1/admin/sellers/{$seller->id}/adjustments", [
            'entry_type' => 'manual_credit',
            'amount_paise' => 100000,
            'reason_note' => 'Opening sale settlement batch',
            'idempotency_key' => 'adj_open_0001',
        ])->assertCreated()->assertJsonPath('balance_after_paise', 100000);

        // Refund debit entered as positive still negates safely
        $this->actingAs($financeAdmin, 'sanctum')->postJson("/api/v1/admin/sellers/{$seller->id}/adjustments", [
            'entry_type' => 'refund_debit',
            'amount_paise' => 20000,
            'reason_note' => 'Customer return refund',
            'idempotency_key' => 'adj_refund_0001',
        ])->assertCreated()->assertJsonPath('balance_after_paise', 80000);

        // Hold blocks payout
        $this->actingAs($financeAdmin, 'sanctum')->postJson("/api/v1/admin/sellers/{$seller->id}/hold", [
            'reason' => 'Awaiting renewed GMP certificate',
        ])->assertOk();

        $this->actingAs($financeAdmin, 'sanctum')->postJson("/api/v1/admin/sellers/{$seller->id}/payouts", [
            'amount_paise' => 50000,
            'method' => 'neft',
            'utr_reference' => 'UTR123456789',
            'reason_note' => 'Weekly payout',
            'idempotency_key' => 'pay_week_0001',
        ])->assertUnprocessable();

        // Release hold & record payout idempotently
        $this->actingAs($financeAdmin, 'sanctum')->deleteJson("/api/v1/admin/sellers/{$seller->id}/hold")->assertOk();

        $first = $this->actingAs($financeAdmin, 'sanctum')->postJson("/api/v1/admin/sellers/{$seller->id}/payouts", [
            'amount_paise' => 50000,
            'method' => 'neft',
            'utr_reference' => 'UTR123456789',
            'reason_note' => 'Weekly payout',
            'idempotency_key' => 'pay_week_0001',
        ])->assertCreated();

        $second = $this->actingAs($financeAdmin, 'sanctum')->postJson("/api/v1/admin/sellers/{$seller->id}/payouts", [
            'amount_paise' => 50000,
            'method' => 'neft',
            'utr_reference' => 'UTR123456789',
            'reason_note' => 'Weekly payout',
            'idempotency_key' => 'pay_week_0001',
        ])->assertOk();

        $this->assertSame($first->json('payout_id'), $second->json('payout_id'));
        $this->assertSame(1, DB::table('seller_payouts')->count());
        $this->assertDatabaseHas('audit_logs', ['action' => 'seller.payout_recorded', 'target_id' => $seller->id]);
    }
}
