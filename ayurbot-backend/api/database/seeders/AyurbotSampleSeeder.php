<?php

namespace Database\Seeders;

use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\DB;

class AyurbotSampleSeeder extends Seeder
{
    public function run(): void
    {
        $now = now();

        $sellerIds = [
            'kottakkal' => DB::table('sellers')->insertGetId([
                'owner_user_id' => 1,
                'name' => 'Kottakkal Heritage Vaidyasala',
                'seller_type' => 'organization',
                'specialty' => 'Classical Kerala Churnas & Kwathas',
                'region' => 'Kottakkal, Kerala',
                'license_number' => 'AYUSH-KL-1984-221',
                'approval_status' => 'approved',
                'payout_hold' => false,
                'bank_last4' => '4821',
                'created_at' => $now,
                'updated_at' => $now,
            ]),
            'joshi' => DB::table('sellers')->insertGetId([
                'owner_user_id' => 1,
                'name' => 'Dr. Rajesh Joshi Ayurvedalaya',
                'seller_type' => 'vaidhya',
                'specialty' => 'Joint Care, Digestion & Immunity',
                'region' => 'Jaipur, Rajasthan',
                'license_number' => 'AYUSH-RJ-2009-440',
                'approval_status' => 'approved',
                'payout_hold' => false,
                'bank_last4' => '9104',
                'created_at' => $now,
                'updated_at' => $now,
            ]),
            'rishikesh' => DB::table('sellers')->insertGetId([
                'owner_user_id' => 1,
                'name' => 'Rishikesh Botanical Rasayana Lab',
                'seller_type' => 'manufacturer',
                'specialty' => 'Adaptogens, Stress & Sleep Balance',
                'region' => 'Rishikesh, Uttarakhand',
                'license_number' => 'GMP-UK-2016-892',
                'approval_status' => 'approved',
                'payout_hold' => true,
                'payout_hold_reason' => 'Pending renewed GMP batch certificate',
                'bank_last4' => '3317',
                'created_at' => $now,
                'updated_at' => $now,
            ]),
        ];

        // Sample ledger lines demonstrating Transfer Due (+), Recovery Due (-), and On Hold states
        DB::table('seller_ledger_entries')->insert([
            [
                'seller_id' => $sellerIds['kottakkal'],
                'entry_type' => 'sale_credit',
                'amount_paise' => 1425000, // +₹14,250.00
                'currency' => 'INR',
                'balance_after_paise' => 1425000,
                'reason_note' => 'Weekly delivered orders credit',
                'idempotency_key' => 'seed_kottakkal_sale_1',
                'created_at' => $now,
            ],
            [
                'seller_id' => $sellerIds['joshi'],
                'entry_type' => 'refund_debit',
                'amount_paise' => -245000, // -₹2,450.00 recovery due
                'currency' => 'INR',
                'balance_after_paise' => -245000,
                'reason_note' => 'Damaged jar refund debit post-settlement',
                'idempotency_key' => 'seed_joshi_refund_1',
                'created_at' => $now,
            ],
            [
                'seller_id' => $sellerIds['rishikesh'],
                'entry_type' => 'sale_credit',
                'amount_paise' => 680000, // +₹6,800.00 (on hold)
                'currency' => 'INR',
                'balance_after_paise' => 680000,
                'reason_note' => 'Weekly delivered orders credit (payout held)',
                'idempotency_key' => 'seed_rishikesh_sale_1',
                'created_at' => $now,
            ],
        ]);
    }
}
