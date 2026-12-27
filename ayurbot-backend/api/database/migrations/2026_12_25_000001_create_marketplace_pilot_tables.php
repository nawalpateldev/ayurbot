<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration {
    public function up(): void
    {
        Schema::table('sellers', function (Blueprint $table) {
            $table->json('consultation_languages')->nullable();
        });

        Schema::create('practitioner_credentials', function (Blueprint $table) {
            $table->id();
            $table->foreignId('seller_id')->unique()->constrained('sellers')->cascadeOnDelete();
            $table->string('credential_type', 120);
            $table->text('credential_reference_encrypted')->nullable();
            $table->enum('status', ['pending', 'approved', 'rejected'])->default('pending')->index();
            $table->foreignId('submitted_by_user_id')->nullable()->constrained('users')->nullOnDelete();
            $table->foreignId('reviewed_by_user_id')->nullable()->constrained('users')->nullOnDelete();
            $table->timestamp('reviewed_at')->nullable()->index();
            $table->string('reviewer_note', 400)->nullable();
            $table->timestamps();
        });

        Schema::create('consultation_requests', function (Blueprint $table) {
            $table->id();
            $table->foreignId('vaidhya_id')->constrained('sellers')->restrictOnDelete();
            $table->string('full_name', 120);
            $table->string('phone', 24);
            $table->string('preferred_language', 40);
            $table->dateTime('preferred_time');
            $table->boolean('consent')->default(false);
            $table->timestamp('consented_at')->nullable();
            $table->enum('status', ['pending', 'accepted', 'declined', 'cancelled'])->default('pending')->index();
            $table->timestamps();
            $table->index(['vaidhya_id', 'status', 'created_at']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('consultation_requests');
        Schema::dropIfExists('practitioner_credentials');
        Schema::table('sellers', function (Blueprint $table) {
            $table->dropColumn('consultation_languages');
        });
    }
};
