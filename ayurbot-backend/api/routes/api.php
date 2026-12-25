<?php

use App\Http\Controllers\Api\V1\Admin\AdminSellerFinanceController;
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
    // Public catalog & reviews
    Route::get('/health', fn () => response()->json(['status' => 'ok', 'service' => 'ayurbot-api']));

    // Seller Web Portal & Seller Android endpoints (role:seller)
    Route::middleware(['auth:sanctum', 'role:seller'])
        ->prefix('seller')
        ->group(function () {
            Route::get('/medicines', [SellerMedicineController::class, 'index']);
            Route::post('/medicines', [SellerMedicineController::class, 'store']);
            Route::put('/medicines/{medicine}', [SellerMedicineController::class, 'update']);
            Route::delete('/medicines/{medicine}', [SellerMedicineController::class, 'destroy']);

            Route::get('/finance/summary', [SellerFinanceController::class, 'summary']);
            Route::get('/finance/ledger', [SellerFinanceController::class, 'ledger']);
            Route::get('/finance/payouts', [SellerFinanceController::class, 'payouts']);
        });

    // Admin Web Dashboard & Finance Reports (web-only, role:admin|finance_admin|super_admin)
    Route::middleware(['auth:sanctum', 'role:admin,finance_admin,super_admin'])
        ->prefix('admin')
        ->group(function () {
            Route::get('/reports/seller-balances', [AdminSellerFinanceController::class, 'balanceReport']);
            Route::get('/sellers/{seller}/ledger', [AdminSellerFinanceController::class, 'ledger']);
            Route::post('/sellers/{seller}/payouts', [AdminSellerFinanceController::class, 'recordPayout']);
            Route::post('/sellers/{seller}/adjustments', [AdminSellerFinanceController::class, 'recordAdjustment']);
            Route::post('/sellers/{seller}/hold', [AdminSellerFinanceController::class, 'setHold']);
            Route::delete('/sellers/{seller}/hold', [AdminSellerFinanceController::class, 'releaseHold']);
        });
});
