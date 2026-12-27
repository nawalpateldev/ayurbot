<?php

use App\Http\Controllers\Api\V1\Admin\AdminModerationController;
use App\Http\Controllers\Api\V1\Admin\AdminSellerFinanceController;
use App\Http\Controllers\Api\V1\Admin\PractitionerCredentialReviewController;
use App\Http\Controllers\Api\V1\AuthController;
use App\Http\Controllers\Api\V1\CatalogController;
use App\Http\Controllers\Api\V1\ConsultationRequestController;
use App\Http\Controllers\Api\V1\Seller\SellerClinicController;
use App\Http\Controllers\Api\V1\Seller\SellerFinanceController;
use App\Http\Controllers\Api\V1\Seller\SellerMedicineController;
use Illuminate\Support\Facades\Route;

/*
|--------------------------------------------------------------------------
| Ayurbot API Routes (/api/v1)
|--------------------------------------------------------------------------
| All seller module routes, folders, and middleware use "seller" instead
| of "vendor" so Composer's api/vendor/ dependency directory never collides.
*/

Route::prefix('v1')->group(function () {
    // Public catalog & health
    Route::get('/health', fn () => response()->json(['status' => 'ok', 'service' => 'ayurbot-api']));
    Route::get('/catalog/medicines', [CatalogController::class, 'medicines'])->middleware('throttle:60,1');
    Route::get('/catalog/vaidhyas', [CatalogController::class, 'vaidhyas'])->middleware('throttle:60,1');
    Route::post('/consultation-requests', [ConsultationRequestController::class, 'store'])->middleware('throttle:10,1');

    // Portal authentication (Sanctum bearer tokens held in React memory)
    Route::post('/auth/login', [AuthController::class, 'login'])->middleware('throttle:10,1');
    Route::middleware('auth:sanctum')->group(function () {
        Route::get('/me', [AuthController::class, 'me']);
        Route::post('/auth/logout', [AuthController::class, 'logout']);
    });

    // Seller Web Portal & Seller Android endpoints (role:seller)
    Route::middleware(['auth:sanctum', 'role:seller'])
        ->prefix('seller')
        ->group(function () {
            Route::get('/clinics', [SellerClinicController::class, 'index']);
            Route::post('/clinics', [SellerClinicController::class, 'store']);
            Route::put('/clinics/{seller}', [SellerClinicController::class, 'update']);

            Route::get('/consultations', [SellerClinicController::class, 'consultations']);
            Route::patch('/consultations/{consultationRequest}', [SellerClinicController::class, 'updateConsultationStatus']);

            Route::get('/medicines', [SellerMedicineController::class, 'index']);
            Route::post('/medicines', [SellerMedicineController::class, 'store']);
            Route::put('/medicines/{medicine}', [SellerMedicineController::class, 'update']);
            Route::delete('/medicines/{medicine}', [SellerMedicineController::class, 'destroy']);

            Route::get('/finance/summary', [SellerFinanceController::class, 'summary']);
            Route::get('/finance/ledger', [SellerFinanceController::class, 'ledger']);
            Route::get('/finance/payouts', [SellerFinanceController::class, 'payouts']);
        });

    // Admin Moderation & Credential Review (web-only, role:admin|super_admin)
    Route::middleware(['auth:sanctum', 'role:admin,super_admin'])
        ->prefix('admin')
        ->group(function () {
            Route::get('/sellers', [AdminModerationController::class, 'sellers']);
            Route::patch('/sellers/{seller}/moderate', [AdminModerationController::class, 'moderateSeller']);

            Route::get('/medicines', [AdminModerationController::class, 'medicines']);
            Route::patch('/medicines/{medicine}/moderate', [AdminModerationController::class, 'moderateMedicine']);

            Route::get('/vaidhyas/credentials', [AdminModerationController::class, 'credentials']);
            Route::put('/vaidhyas/{seller}/credential', [PractitionerCredentialReviewController::class, 'submit']);
            Route::patch('/vaidhyas/{seller}/credential/review', [PractitionerCredentialReviewController::class, 'review']);
        });

    // Admin Dashboard Overview, Finance Reports & Audit Trail (web-only)
    Route::middleware(['auth:sanctum', 'role:admin,finance_admin,super_admin'])
        ->prefix('admin')
        ->group(function () {
            Route::get('/overview', [AdminModerationController::class, 'overview']);
            Route::get('/audit-logs', [AdminModerationController::class, 'auditLogs']);

            Route::get('/reports/seller-balances', [AdminSellerFinanceController::class, 'balanceReport']);
            Route::get('/sellers/{seller}/ledger', [AdminSellerFinanceController::class, 'ledger']);
            Route::post('/sellers/{seller}/payouts', [AdminSellerFinanceController::class, 'recordPayout']);
            Route::post('/sellers/{seller}/adjustments', [AdminSellerFinanceController::class, 'recordAdjustment']);
            Route::post('/sellers/{seller}/hold', [AdminSellerFinanceController::class, 'setHold']);
            Route::delete('/sellers/{seller}/hold', [AdminSellerFinanceController::class, 'releaseHold']);
        });
});
