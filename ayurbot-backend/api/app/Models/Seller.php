<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\HasMany;

class Seller extends Model
{
    protected $fillable = [
        'owner_user_id',
        'name',
        'seller_type',
        'specialty',
        'region',
        'license_number',
        'bio',
        'approval_status',
        'moderation_note',
        'payout_hold',
        'payout_hold_reason',
        'bank_account_encrypted',
        'ifsc_encrypted',
        'upi_encrypted',
        'bank_last4',
    ];

    protected $hidden = [
        'bank_account_encrypted',
        'ifsc_encrypted',
        'upi_encrypted',
    ];

    protected $casts = [
        'payout_hold' => 'boolean',
    ];

    public function medicines(): HasMany
    {
        return $this->hasMany(Medicine::class);
    }

    public function ledgerEntries(): HasMany
    {
        return $this->hasMany(SellerLedgerEntry::class)->latest('id');
    }

    public function payouts(): HasMany
    {
        return $this->hasMany(SellerPayout::class)->latest('id');
    }

    public function currentBalancePaise(): int
    {
        return (int) $this->ledgerEntries()->sum('amount_paise');
    }
}
