<?php

namespace App\Http\Controllers\Api\V1\Seller;

use App\Http\Controllers\Controller;
use App\Models\Seller;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class SellerFinanceController extends Controller
{
    public function summary(Request $request): JsonResponse
    {
        $sellers = Seller::where('owner_user_id', $request->user()->id)->get();
        $ids = $sellers->pluck('id');

        $entries = \DB::table('seller_ledger_entries')->whereIn('seller_id', $ids)->get();
        $balance = (int) $entries->sum('amount_paise');

        return response()->json([
            'currency' => 'INR',
            'gross_sales_paise' => (int) $entries->where('entry_type', 'sale_credit')->sum('amount_paise'),
            'fees_paise' => (int) $entries->whereIn('entry_type', ['platform_commission', 'gateway_fee', 'tax_tds_tcs'])->sum('amount_paise'),
            'refunds_paise' => (int) $entries->where('entry_type', 'refund_debit')->sum('amount_paise'),
            'payouts_paise' => (int) $entries->where('entry_type', 'payout_debit')->sum('amount_paise'),
            'current_balance_paise' => $balance,
            'balance_status' => match (true) {
                $balance > 0 => 'transfer_due',
                $balance < 0 => 'recovery_due',
                default => 'settled',
            },
            'payout_hold' => $sellers->contains('payout_hold', true),
        ]);
    }

    public function ledger(Request $request): JsonResponse
    {
        $ids = Seller::where('owner_user_id', $request->user()->id)->pluck('id');
        return response()->json(
            \DB::table('seller_ledger_entries')->whereIn('seller_id', $ids)->orderByDesc('id')->paginate(30)
        );
    }

    public function payouts(Request $request): JsonResponse
    {
        $ids = Seller::where('owner_user_id', $request->user()->id)->pluck('id');
        return response()->json(
            \DB::table('seller_payouts')->whereIn('seller_id', $ids)->orderByDesc('id')->paginate(25)
        );
    }
}
