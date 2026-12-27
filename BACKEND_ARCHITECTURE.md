# Ayurbot — Backend Architecture (`ayurbot-backend`)

> **Repository Strategy**: Standalone repository **`ayurbot-backend`** (completely separate from the Android mobile repository)  
> **Stack**: **Laravel REST API** (Sanctum + Queue/Horizon + MySQL/PostgreSQL + Redis + S3-compatible CDN) + **React Web Portals** (`/seller/*` and `/admin/*`)  
> **Folder Naming Rule**: Source folders, modules, and routes use **`seller/`** (not `vendor/`) because PHP/Composer reserves `vendor/` for third-party dependencies.  
> **API Base & Versioning**: `https://api.ayurbot.in/api/v1` (OpenAPI 3.1 documented)  
> **Design System**: Shared **Obsidian & Champagne Luxe** tokens (`#16181D`, `#F7F7F8`, `#FFFFFF`, `#A97535`, `#0F7B55`) across both web portals and Android.

---

## 1. Repository Isolation & High-Level Topology

Keeping `ayurbot-backend` independent from the Android repository isolates server secrets, database migrations, payment webhook keys, SMTP/SES credentials, and web releases from Google Play release cycles.

```text
┌──────────────────────┐ ┌──────────────────────┐ ┌──────────────────────┐ ┌─────────────────────┐
│ Customer Android App │ │  Seller Android App  │ │  Seller Web Portal   │ │ Admin Web Dashboard │
│ (Android Repo)       │ │  (Android Repo)      │ │  React (/seller/*)   │ │ React (/admin/*)    │
└──────────┬───────────┘ └──────────┬───────────┘ └──────────┬───────────┘ └──────────┬──────────┘
           │                        │                        │                        │
           └───────────┬────────────┘                        └───────────┬────────────┘
                       ▼ HTTPS / TLS 1.3 + Sanctum Bearer / Cookie       ▼
┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
│                             ayurbot-backend — Laravel API (/api/v1)                             │
│  Auth & OTP  │  Catalog & Search  │  Cart & Orders (ACID)  │  Dual Photo Reviews  │  Ledger &   │
│  RBAC Guards │  Moderation Queue  │  Payment Webhooks      │  Vendor Bulk CSV     │  Settlements│
└───────────────────────────────┬───────────────────────────────────┬─────────────────────────────┘
                                │                                   │
          ┌─────────────────────┼──────────────────┐                ▼
          ▼                     ▼                  ▼      ┌──────────────────────────┐
┌──────────────────┐  ┌──────────────────┐  ┌──────────┐  │ S3-Compatible Storage +  │
│ MySQL / Postgres │  │  Redis Cache &   │  │ External │  │ CDN (EXIF-stripped imgs, │
│ ACID Txns + FTS  │  │  Laravel Horizon │  │ Mailer & │  │ thumbnails, invoices,    │
│ Append-Only      │  │  (Queues: OTP,   │  │ Razorpay │  │ CSV/PDF exports)         │
│ Ledger & Audits  │  │  Media, Exports) │  │ Stripe   │  └──────────────────────────┘
└──────────────────┘  └──────────────────┘  └──────────┘
```

### Recommended `ayurbot-backend` Sub-Domains / Modules
- `api/` — Laravel 11+ REST API (controllers, FormRequests, Policies, Services, Jobs, Migrations, Seeders, Pest/PHPUnit tests).
- `web/` — React + TypeScript + Vite SPA hosting **two strictly role-isolated route groups** sharing one design-system package:
  - `web/src/features/seller/` (`/seller/*`) — **Seller Web Portal** (accessible to `role:seller`; avoids colliding with Composer's `api/vendor/` dependencies folder)
  - `web/src/features/admin/` (`/admin/*`) — **Admin Web Dashboard** (accessible to `role:admin`, `role:finance_admin`, `role:super_admin`)
- `openapi/` — `openapi.yaml` contract shared with Android Retrofit/Ktor clients.
- `infra/` — Docker Compose (local MySQL, Redis, Mailpit), GitHub Actions CI/CD, Terraform/deployment manifests.

---

## 2. Role-Based Access Control (RBAC)

| Role | Mobile Access | Web Portal Access | Data Scope |
| :--- | :--- | :--- | :--- |
| `guest` | Customer storefront only | Public catalog/reviews | Approved vendors, approved medicines, public reviews only |
| `customer` | Customer App | Optional web checkout later | Own profile, cart, wishlist, orders, own reviews |
| `seller` | Seller App (+ Customer App) | `/seller/*` Seller Web Portal | Own clinics (`owner_user_id`), own medicines, own orders, own ledger/payouts, replies to reviews on own items |
| `finance_admin` | None | `/admin/settlements/*`, `/admin/reports/*` | Read vendors/orders; execute payouts, refunds, holds, adjustments (optional maker-checker threshold) |
| `admin` / `super_admin` | None (Web-Only) | `/admin/*` Full Console | Full moderation, user management, payment gateway toggles, review/photo moderation, audit logs |

Every authenticated endpoint enforces **both** Laravel route middleware (`auth:sanctum`, `role:...`) and resource-level **Policies** checking `vendor_id` / `owner_user_id` ownership to guarantee zero cross-tenant leaks.

---

## 3. Relational Database Schema & Key Indexes

### Core Tables

| Table | Purpose | Key Columns & Indexes |
| :--- | :--- | :--- |
| `users` | Accounts across roles | `id`, `first_name`, `last_name`, `email` (unique), `phone`, `password_hash` (Argon2id, nullable for Google-only), `google_sub` (unique, nullable), `email_verified_at`, `role`, `account_status`, `dosha_profile`, `address`, `city`, `state`, `country`, `pincode`, `profile_completed`, `deleted_at` |
| `email_otps` | Hashed Email OTP challenges | `id`, `email` (idx), `purpose` (`signup`/`login`/`reset`), `code_hash`, `signup_payload_json` (encrypted), `attempts`, `max_attempts` (5), `expires_at` (idx), `consumed_at`, `ip_hash` |
| `vendors` | Clinics, Vaidyas & manufacturers | `id`, `owner_user_id` (fk, idx), `name`, `vendor_type`, `specialty`, `region`, `license_number`, `bio`, `approval_status` (idx), `moderation_note`, `payout_hold` (bool), `payout_hold_reason`, `bank_account_encrypted`, `ifsc_encrypted`, `upi_encrypted`, `bank_last4` |
| `medicines` | Herbal catalog listings | `id`, `vendor_id` (fk, idx), `name`, `brand_name`, `category` (idx), `dosha_suitability` (idx), `description`, `symptoms`, `diseases`, `usage_instructions`, `ingredients`, `dosage`, `price_paise` (bigint), `stock_qty` (idx), `unit_label`, `image_url`, `approval_status` (idx), `vendor_approval_status` (idx), `moderation_note`, **FULLTEXT** index across searchable text fields |
| `wishlists` | Saved customer herbs | `user_id` + `medicine_id` (composite PK), `created_at` |
| `cart_items` | Persistent shopping cart | `id`, `user_id` (fk), `medicine_id` (fk), `quantity`, unique(`user_id`, `medicine_id`) |
| `orders` | Multi-vendor line orders | `id`, `order_number` (unique), `customer_user_id` (idx), `vendor_id` (idx), `medicine_id`, `quantity`, `unit_price_paise`, `subtotal_paise`, `gateway_fee_paise`, `commission_paise`, `total_paise`, `shipping_address`, `contact_phone`, `payment_gateway_code`, `payment_status`, `payment_reference`, `order_status` (idx), `courier_name`, `tracking_id`, `dispatch_note`, `idempotency_key` (unique), `created_at` (idx) |
| `order_status_history` | Fulfillment timeline | `id`, `order_id` (idx), `from_status`, `to_status`, `actor_user_id`, `note`, `created_at` |
| `reviews` | Dual reviews (medicine & seller) | `id`, `target_type` (`medicine`/`vendor`, idx), `target_id` (idx), `order_id` (fk, verified purchase), `author_user_id`, `rating` (1–5), `comment`, `vendor_reply`, `vendor_replied_at`, `moderation_status` (`visible`/`hidden`/`removed`), `moderation_note` |
| `review_media` | Customer photos attached to reviews | `id`, `review_id` (fk, idx), `object_key`, `cdn_url`, `thumb_url`, `mime_type`, `size_bytes`, `exif_stripped` (bool), `moderation_status`, `moderation_note` |
| `payment_gateways` | Dynamic checkout configuration | `id`, `code` (unique), `display_name`, `provider_type`, `enabled` (idx), `mode` (`sandbox`/`live`), `fee_percent`, `instructions`, `sort_order`, `config_encrypted` (webhook secrets stay server-only) |
| `vendor_ledger_entries` | **Append-only double-entry vendor ledger** | `id`, `vendor_id` (fk, idx), `order_id` (nullable), `payout_id` (nullable), `entry_type` (`sale_credit`, `platform_commission`, `gateway_fee`, `tax_tds_tcs`, `cod_adjustment`, `refund_debit`, `manual_credit`, `manual_debit`, `payout_debit`, `recovery_credit`), `amount_paise` (signed bigint: `+` payable to vendor, `-` receivable from vendor), `currency` (`INR`), `balance_after_paise`, `reason_note`, `idempotency_key` (unique), `actor_user_id`, `created_at` (idx) |
| `vendor_payouts` | Transfers, recoveries & settlement batches | `id`, `vendor_id` (fk, idx), `direction` (`payout_to_vendor`/`recovery_from_vendor`), `amount_paise`, `method` (`neft`/`imps`/`upi`/`bank_transfer`), `utr_reference`, `status` (`pending_approval`/`processing`/`completed`/`failed`/`reversed`), `approved_by_user_id`, `reason_note`, `idempotency_key` (unique), `settled_at` |
| `audit_logs` | Immutable governance & financial trail | `id`, `actor_user_id` (idx), `actor_role`, `action` (idx), `target_type`, `target_id` (idx), `before_json`, `after_json`, `reason_note`, `ip_address`, `user_agent`, `created_at` |

> **Monetary Integrity**: Store all money values in **integer paise** (`BIGINT`), never floating point, to guarantee exact zero-drift accounting.

### Ayurbot 2.0 Live Firestore Collections (Current Mobile MVP)
Existing wire names (`vendors`, `vendorId`, `vendorOwnerUid`, `vendorName`, `vendorType`, `vendorApprovalStatus`, `role: "vendor"`, `targetType: "vendor"`) stay unchanged for zero-downtime compatibility, while Kotlin code/UI use `Seller`/`Sellers`. New collections added for consult-to-commerce and AI personalization:
- `prakriti_assessments` — Customer-owned AI Prakriti quiz results (`userId`, `language`, `vataScore`, `pittaScore`, `kaphaScore`, `primaryDosha`, `headline`, `summary`, `dailyRoutine[]`, `dietTips[]`, `recommendedCategories[]`, `createdAt`).
- `consultations` — Customer ↔ Vaidya tele-consultation bookings (`customerUserId`, `customerName`, `customerPhone`, `vendorId`, `vendorOwnerUid`, `vendorName`, `slotDate`, `slotTime`, `language`, `concerns`, `feeInr`, `meetingLink` strictly `https://`, `status`, `createdAt`, `updatedAt`).
- `prescriptions` — Immutable seller-issued e-prescriptions linked to consultations (`consultationId`, `customerUserId`, `customerName`, `vendorId`, `vendorOwnerUid`, `vendorName`, `notes`, `lifestyleAdvice`, `items[]` referencing approved medicines, `createdAt`).
- **New fields on existing collections**: `users.preferredLang` (`en`/`hi`), `vendors.consultationFeeInr`, `vendors.languagesSpoken`, `medicines.dmraStatus` (`screened`/`flagged`), `medicines.dmraFlaggedTerms`, `medicines.disclaimerAccepted`.
- **Cloud AI Runtime (Provider-Agnostic)**: Core Prakriti quiz, DMRA safety prompts, and wellness chat live behind pure-Kotlin `AiWellnessService` / `AiTextProvider` interfaces with zero Firebase dependency. The current Android build injects `FirebaseAiTextProvider` (Firebase AI Logic + App Check, zero client-side `GEMINI_API_KEY`), and any other backend (OpenAI, Anthropic, or `ayurbot-backend` REST proxy) can be swapped in without modifying domain logic or ViewModels.

---

## 4. REST API Catalog (`/api/v1`)

### A. Public Storefront (No Auth Required)
- `GET /catalog/vendors` — Approved vendors (paginated, cached in Redis)
- `GET /catalog/medicines` — Approved medicines (`?q=&category=&dosha=&sort=&cursor=`, strict multi-field search)
- `GET /catalog/medicines/{id}` — Full detail, live stock, seller summary
- `GET /reviews?target_type=medicine|vendor&target_id=&with_photos=true|false` — Public visible reviews + photo strips

### B. Authentication & OTP (See `AUTH_AND_OTP_SPEC.md`)
- `POST /auth/otp/request` — Request 6-digit Email OTP (rate-limited)
- `POST /auth/otp/verify` — Verify OTP, create/verify user, issue Sanctum token
- `POST /auth/login` — Email/username + password login
- `POST /auth/google` — Verify Google ID token server-side & link/issue Sanctum token
- `POST /auth/logout` — Revoke current token
- `GET /me` / `PUT /me` / `DELETE /me` — Profile, delivery details, DPDP account deletion request

### C. Customer Endpoints (`role:customer|vendor`)
- `GET /wishlist` / `POST /wishlist/{medicineId}` / `DELETE /wishlist/{medicineId}`
- `GET /cart` / `PUT /cart/{medicineId}` / `DELETE /cart/{medicineId}` / `POST /cart/sync` (guest merge with live stock report)
- `GET /payment-gateways` — Active enabled gateways (public hints only, never secret keys)
- `POST /orders` — Atomic checkout (`Idempotency-Key` header required; row-locks `medicines.stock_qty`)
- `GET /orders` / `GET /orders/{id}` / `POST /orders/{id}/cancel`
- `POST /reviews` — Create review for `medicine` or `vendor` (verifies delivered order)
- `POST /reviews/{id}/media` — Pre-signed upload URL or multipart upload (max 3 images, MIME/size check, queues EXIF stripping + thumbnailing)

### D. Seller Endpoints (`role:seller`, scoped strictly to own `seller_id`)
- `GET /seller/clinics` / `POST /seller/clinics` / `PUT /seller/clinics/{id}` / `POST /seller/clinics/{id}/documents`
- `GET /seller/medicines` (supports `?stock=low|out&status=`) / `POST /seller/medicines` / `PUT /seller/medicines/{id}` / `DELETE /seller/medicines/{id}`
- `POST /seller/medicines/import-csv` (async queued job with row-level error report) / `GET /seller/medicines/export-csv`
- `GET /seller/orders` / `PATCH /seller/orders/{id}/status` (courier, tracking ID, dispatch note) / `GET /seller/orders/{id}/packing-slip.pdf`
- `GET /seller/reviews` / `POST /seller/reviews/{id}/reply`
- `GET /seller/finance/summary` — Read-only `gross_sales`, `fees`, `refunds`, `payouts`, `current_balance` (`+ / - / 0`), `payout_hold`
- `GET /seller/finance/ledger` / `GET /seller/finance/payouts` — Paginated ledger & UTR history
- `PUT /seller/finance/payout-account` — Update bank/IFSC/UPI (stored encrypted, triggers re-verification)

### E. Admin Web Endpoints (`role:admin|finance_admin|super_admin`, Web-Only)
- `GET /admin/analytics/overview` — GMV, orders, pending queues, top symptoms, active vendors
- `GET /admin/vendors` / `POST /admin/vendors/{id}/moderate` (`approved`/`rejected`/`suspended` + mandatory `moderation_note`)
- `GET /admin/medicines` / `POST /admin/medicines/{id}/moderate` (mandatory `moderation_note` on reject)
- `GET /admin/orders` / `POST /admin/orders/{id}/refund` (triggers customer refund + vendor ledger debit)
- `GET /admin/users` / `PATCH /admin/users/{id}/status`
- `GET /admin/reviews` / `POST /admin/reviews/{id}/moderate` / `POST /admin/review-media/{id}/moderate`
- `GET /admin/payment-gateways` / `POST /admin/payment-gateways` / `PUT /admin/payment-gateways/{id}` / `DELETE /admin/payment-gateways/{id}`
- `GET /admin/audit-logs` — Searchable immutable log
- **Vendor Payments, Refunds & Balance Reports**:
  - `GET /admin/reports/vendor-balances` — Filters: `?status=transfer_due|recovery_due|on_hold|settled&from=&to=&q=`
  - `GET /admin/reports/vendor-balances/export` — Queued CSV / PDF reconciliation report download
  - `GET /admin/vendors/{id}/ledger` — Complete line-item statement
  - `POST /admin/vendors/{id}/payouts` — Execute/record transfer (`Idempotency-Key`, blocks if balance `<= 0` or `payout_hold == true`, stores UTR & posts `payout_debit`)
  - `POST /admin/vendors/{id}/adjustments` — Manual credit/debit (`reason_note` mandatory, optional maker-checker approval over configured threshold)
  - `POST /admin/vendors/{id}/hold` / `DELETE /admin/vendors/{id}/hold` — Pause/resume payouts with reason

### F. Webhooks (Public URL, Strict HMAC Signature Verification)
- `POST /webhooks/razorpay` / `POST /webhooks/stripe` — Verify raw body HMAC signature, idempotency event ID, update `orders.payment_status` and post `vendor_ledger_entries` inside DB transaction.

---

## 5. React Web Portals (`ayurbot-backend/web`)

### Seller Web Portal (`/seller/*` — `web/src/features/seller/`)
1. **Dashboard**: Pending orders, low-stock count, rating summary, and live balance badge (`Transfer Due +` / `Recovery Due -` / `Settled`).
2. **Clinic Profile & Documents**: Multi-clinic switcher, license upload, Admin `moderation_note` banner & resubmission action.
3. **Catalog & Bulk Inventory**: Paginated filterable table, inline stock adjustments, low/out-of-stock highlights, CSV/Excel bulk import with row-error download, export.
4. **Orders & Packing Slips**: Status tabs, bulk dispatch update, courier/tracking ID capture, printable PDF packing slip & GST invoice preview.
5. **Reviews & Replies**: Medicine & seller reviews filterable by rating and *"With Photos"*, zoomable lightbox, inline vendor reply box.
6. **Earnings & Ledger (Read-Only)**: Net balance card, breakdown of gross sales, commissions, gateway fees, refunds, payout UTR history, and masked bank/UPI settings.

### Admin Web Dashboard (`/admin/*`, Web-Only)
1. **Executive Analytics**: GMV trend, orders by status, pending moderation counters, total vendor payables vs. recoverable negative balances.
2. **Vendor Approval Queue**: License inspection, approve/reject/suspend modal requiring `moderation_note`.
3. **Medicine Moderation Queue**: Ayurvedic field preview, approve/reject with mandatory `moderation_note`.
4. **Order Monitor & Refunds**: Cross-vendor search, customer refund action with automatic vendor ledger debit.
5. **Vendor Payments & Balance Reports**:
   - KPI strip: **Total Payable (`+`)**, **Total Recoverable (`-`)**, **On Hold**, **Settled This Period**.
   - Filter pills: *Transfer Due*, *Recovery Due*, *On Hold*, *Settled*.
   - One-click actions: *Record Transfer (UTR)*, *Add Refund / Debit*, *Manual Adjustment*, *Hold / Release Payout*, *View Ledger*, *Export CSV/PDF*.
6. **User Directory & Review/Photo Moderation**: Customer/vendor account status controls, hide/remove flagged reviews or customer photos with reason notes.
7. **Payment Gateway Config**: Dynamic enable/disable, sandbox/live toggle, fee percentage, sort order, instructions (secrets write-only/masked).
8. **Audit Log Viewer**: Immutable filterable timeline of every moderation, gateway, and financial action.

---

## 6. Security, Caching & Firestore → Laravel Migration Seam

- **CORS**: Strict allowlist matching only deployed Admin/Vendor web domains (never `*` with credentials).
- **Rate Limiting**: Tiered limits on OTP request (per email & IP), login, public search, checkout, and file uploads.
- **Image Pipeline**: Client compresses before upload → server validates magic-byte MIME (`image/jpeg`, `image/png`, `image/webp`) and max size → queue strips **all EXIF/GPS metadata**, generates clean `webp` thumbnail + full image, publishes via CDN.
- **Migration Seam from Live Firestore MVP**: The Android app isolates all data access behind `AyurbotRepository` and `PaymentGatewayRegistry`. Once `ayurbot-backend` is deployed, introduce a Retrofit/Ktor `AyurbotApiDataSource` implementing the same repository interface and switch features progressively via a remote/build config flag (`auth`, `catalog`, `cart/orders`, `reviews+media`, `wishlist`) while migrating existing Firestore records via a one-time idempotent Laravel Artisan importer.
