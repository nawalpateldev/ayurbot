<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use LogicException;

/**
 * Append-only double-entry ledger line item in integer paise.
 * Positive (+) = payable to seller; Negative (-) = recoverable from seller.
 */
class SellerLedgerEntry extends Model
{
    public $timestamps = false;

    protected $fillable = [
        'seller_id',
        'order_id',
        'payout_id',
        'entry_type',
        'amount_paise',
        'currency',
        'balance_after_paise',
        'reason_note',
        'idempotency_key',
        'actor_user_id',
        'created_at',
    ];

    protected static function booted(): void
    {
        static::updating(fn () => throw new LogicException('Ledger entries are immutable and cannot be updated.'));
        static::deleting(fn () => throw new LogicException('Ledger entries are immutable and cannot be deleted.'));
    }

    public function seller(): BelongsTo
    {
        return $this->belongsTo(Seller::class);
    }
}
