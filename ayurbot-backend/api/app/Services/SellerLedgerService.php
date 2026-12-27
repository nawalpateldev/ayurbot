<?php

namespace App\Services;

use App\Models\Seller;
use App\Models\SellerLedgerEntry;
use Illuminate\Support\Facades\DB;
use InvalidArgumentException;

class SellerLedgerService
{
    /**
     * Atomically appends an immutable ledger entry while locking the seller row
     * so concurrent refunds/payouts cannot drift balance_after_paise.
     */
    public function appendEntry(
        Seller $seller,
        string $entryType,
        int $amountPaise,
        string $reasonNote,
        string $idempotencyKey,
        ?int $actorUserId = null,
        ?int $orderId = null,
        ?int $payoutId = null
    ): SellerLedgerEntry {
        if ($amountPaise === 0) {
            throw new InvalidArgumentException('Ledger adjustment amount must be non-zero.');
        }

        return DB::transaction(function () use (
            $seller,
            $entryType,
            $amountPaise,
            $reasonNote,
            $idempotencyKey,
            $actorUserId,
            $orderId,
            $payoutId
        ) {
            $existing = SellerLedgerEntry::where('idempotency_key', $idempotencyKey)->first();
            if ($existing) {
                return $existing;
            }

            $lockedSeller = Seller::whereKey($seller->id)->lockForUpdate()->firstOrFail();
            $currentBalance = (int) SellerLedgerEntry::where('seller_id', $lockedSeller->id)->sum('amount_paise');
            $nextBalance = $currentBalance + $amountPaise;

            return SellerLedgerEntry::create([
                'seller_id' => $lockedSeller->id,
                'order_id' => $orderId,
                'payout_id' => $payoutId,
                'entry_type' => $entryType,
                'amount_paise' => $amountPaise,
                'currency' => 'INR',
                'balance_after_paise' => $nextBalance,
                'reason_note' => trim($reasonNote),
                'idempotency_key' => $idempotencyKey,
                'actor_user_id' => $actorUserId,
                'created_at' => now(),
            ]);
        });
    }
}
