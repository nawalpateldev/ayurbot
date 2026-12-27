<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration {
    public function up(): void
    {
        Schema::create('sellers', function (Blueprint $table) {
            $table->id();
            $table->foreignId('owner_user_id')->constrained('users')->cascadeOnDelete();
            $table->string('name', 120);
            $table->enum('seller_type', ['vaidhya', 'organization', 'manufacturer'])->default('vaidhya');
            $table->string('specialty', 120);
            $table->string('region', 80);
            $table->string('license_number', 60);
            $table->text('bio')->nullable();
            $table->enum('approval_status', ['pending', 'approved', 'rejected', 'suspended'])->default('pending')->index();
            $table->string('moderation_note', 400)->nullable();
            $table->boolean('payout_hold')->default(false)->index();
            $table->string('payout_hold_reason', 250)->nullable();
            $table->text('bank_account_encrypted')->nullable();
            $table->text('ifsc_encrypted')->nullable();
            $table->text('upi_encrypted')->nullable();
            $table->string('bank_last4', 4)->nullable();
            $table->timestamps();
        });

        Schema::create('medicines', function (Blueprint $table) {
            $table->id();
            $table->foreignId('seller_id')->constrained('sellers')->cascadeOnDelete();
            $table->string('name', 120);
            $table->string('brand_name', 120)->nullable();
            $table->enum('category', ['churna', 'rasayana', 'taila', 'kwatha', 'vati', 'asava'])->index();
            $table->enum('dosha_suitability', ['vata', 'pitta', 'kapha', 'tridosha'])->index();
            $table->text('description');
            $table->text('symptoms')->nullable();
            $table->text('diseases')->nullable();
            $table->text('usage_instructions')->nullable();
            $table->string('ingredients', 300)->nullable();
            $table->string('dosage', 200)->nullable();
            $table->unsignedBigInteger('price_paise');
            $table->unsignedInteger('stock_qty')->default(0)->index();
            $table->string('unit_label', 40);
            $table->string('image_url', 500)->nullable();
            $table->enum('approval_status', ['pending', 'approved', 'rejected'])->default('pending')->index();
            $table->enum('seller_approval_status', ['pending', 'approved', 'rejected', 'suspended'])->default('pending')->index();
            $table->string('moderation_note', 400)->nullable();
            $table->timestamps();
        });

        Schema::create('email_otps', function (Blueprint $table) {
            $table->id();
            $table->string('email', 160)->index();
            $table->enum('purpose', ['signup', 'login', 'reset']);
            $table->string('code_hash', 128);
            $table->text('signup_payload_encrypted')->nullable();
            $table->unsignedTinyInteger('attempts')->default(0);
            $table->unsignedTinyInteger('max_attempts')->default(5);
            $table->timestamp('expires_at')->index();
            $table->timestamp('consumed_at')->nullable();
            $table->string('ip_hash', 128)->nullable();
            $table->timestamps();
        });

        Schema::create('seller_payouts', function (Blueprint $table) {
            $table->id();
            $table->foreignId('seller_id')->constrained('sellers')->restrictOnDelete();
            $table->enum('direction', ['payout_to_seller', 'recovery_from_seller']);
            $table->unsignedBigInteger('amount_paise');
            $table->enum('method', ['neft', 'imps', 'upi', 'bank_transfer']);
            $table->string('utr_reference', 80)->nullable();
            $table->enum('status', ['pending_approval', 'processing', 'completed', 'failed', 'reversed'])->default('pending_approval')->index();
            $table->foreignId('approved_by_user_id')->nullable()->constrained('users')->nullOnDelete();
            $table->string('reason_note', 300);
            $table->string('idempotency_key', 100)->unique();
            $table->timestamp('settled_at')->nullable();
            $table->timestamps();
        });

        // Append-only double-entry ledger (integer paise: + payable to seller, - receivable from seller)
        Schema::create('seller_ledger_entries', function (Blueprint $table) {
            $table->id();
            $table->foreignId('seller_id')->constrained('sellers')->restrictOnDelete();
            $table->unsignedBigInteger('order_id')->nullable()->index();
            $table->foreignId('payout_id')->nullable()->constrained('seller_payouts')->nullOnDelete();
            $table->enum('entry_type', [
                'sale_credit',
                'platform_commission',
                'gateway_fee',
                'tax_tds_tcs',
                'cod_adjustment',
                'refund_debit',
                'manual_credit',
                'manual_debit',
                'payout_debit',
                'recovery_credit',
            ])->index();
            $table->bigInteger('amount_paise');
            $table->char('currency', 3)->default('INR');
            $table->bigInteger('balance_after_paise');
            $table->string('reason_note', 300);
            $table->string('idempotency_key', 100)->unique();
            $table->foreignId('actor_user_id')->nullable()->constrained('users')->nullOnDelete();
            $table->timestamp('created_at')->useCurrent()->index();
        });

        Schema::create('audit_logs', function (Blueprint $table) {
            $table->id();
            $table->foreignId('actor_user_id')->nullable()->constrained('users')->nullOnDelete();
            $table->string('actor_role', 40);
            $table->string('action', 120)->index();
            $table->string('target_type', 60);
            $table->unsignedBigInteger('target_id')->index();
            $table->json('before_json')->nullable();
            $table->json('after_json')->nullable();
            $table->string('reason_note', 400)->nullable();
            $table->string('ip_address', 64)->nullable();
            $table->timestamp('created_at')->useCurrent()->index();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('audit_logs');
        Schema::dropIfExists('seller_ledger_entries');
        Schema::dropIfExists('seller_payouts');
        Schema::dropIfExists('email_otps');
        Schema::dropIfExists('medicines');
        Schema::dropIfExists('sellers');
    }
};
