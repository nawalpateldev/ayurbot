# Ayurbot — Project Goals & Product Specification

> **Brand**: Ayurbot (`ayurbot.in`)  
> **Application IDs (Android)**: `com.aistudio.ayurbot.krmvxa` (Customer) · `in.ayurbot.sellers` (Ayurbot Sellers)  
> **Visual Identity**: **Obsidian & Champagne Luxe** (Crisp Alabaster `#F7F7F8`, White Hairline Cards `#FFFFFF`/`#E2E4E9`, Obsidian `#16181D`, Champagne Gold `#A97535`, Emerald Micro-Badges `#0F7B55`)  
> **Last Updated**: 2026-12-27

---

## 1. Mission & Vision

**Ayurbot** is a trusted, multi-seller Ayurvedic **consult-to-commerce** ecosystem connecting urban India wellness shoppers (bilingual **English + Hindi**) directly with verified regional **Vaidhyas, Ayurvedic clinics, organizations, and GMP manufacturers** across India.

The platform solves four core market problems:
1. **Discovery & Prakriti Guidance**: Shoppers explore via a bilingual **AI Prakriti quiz & wellness Q&A** (powered by Firebase AI Logic with App Check) or search strictly by symptoms, diseases, formulations, dosha balance, brand, or Vaidya.
2. **Consult-to-Commerce Continuity**: Shoppers book 1:1 verified Vaidya tele-consultations, join video calls via seller-supplied HTTPS links, receive digital e-prescriptions, and add all prescribed approved items to cart in one tap.
3. **Trust, Moderation & DMRA Compliance**: Listings are screened against India's **Drugs & Magic Remedies Act (DMRA), 1954** with hard blocks on prohibited claims; Admin approves every seller and medicine; dual verified-purchase reviews support optional photos.
4. **Financial & Operational Governance**: Sellers use the standalone **Ayurbot Sellers** app (`in.ayurbot.sellers`) and web portal, while Platform Admins manage approvals, gateways, refunds, and settlements from a dedicated web-only console.

---

## 2. Multi-Surface Ecosystem

| Surface | Repository | Primary Users | Purpose |
| :--- | :--- | :--- | :--- |
| **Customer Android App (`:app`)** | Android repo (this workspace) | Guest & Signed-in Shoppers | Open storefront without login, bilingual EN/HI toggle, AI Prakriti quiz & streaming wellness assistant, Vaidya tele-consult booking & one-tap e-prescription cart, strict search, wishlist, live stock checks, atomic checkout, order tracking, and photo reviews. |
| **Ayurbot Sellers Android App (`:sellers`)** | Android repo (this workspace) | Vaidyas, Clinics & Manufacturers | Standalone app (`in.ayurbot.sellers`) with clinic switcher, consultation fee & languages config, live DMRA 1954 claim screening on medicine listings, incoming tele-consult confirmation (HTTPS meeting links), e-prescription builder, order dispatch tracking, and review viewing. |
| **Seller Web Portal** (`/seller/*`) | Separate repo: **`ayurbot-backend`** (React + Laravel API) | Vaidyas, Clinics & Manufacturers | Desktop-grade bulk medicine CSV/Excel import & export, full inventory matrix, printable packing/shipping slips, clinic license document uploads, moderation resubmissions, customer review replies, and read-only earnings/refunds/balance ledger (`+ / - / 0`) & payout UTR history. |
| **Admin Web Dashboard** (`/admin/*`, **Web-Only**) | Separate repo: **`ayurbot-backend`** (React + Laravel API) | Platform Administrators | Analytics KPIs, Vendor & Medicine approval/rejection queues with mandatory `moderationNote`, cross-vendor order monitor, user directory, dynamic payment gateway config, review & photo moderation, immutable `audit_logs`, and **Vendor Payments, Refunds & Balance Reconciliation Reports** (*Transfer Due*, *Recovery Due*, *On Hold*, *Settled*). |

> **Hard Rule**: Admin functionality **never** ships inside the Android mobile apps. It lives strictly on the web dashboard.

---

## 3. Core Personas

### A. Health-Conscious Shopper (Guest & Customer)
- Wants to browse medicines, categories, dosha filters, and reviews **immediately without signing in**.
- Needs strict, honest search by symptom (e.g., *cough*, *acidity*, *joint pain*, *insomnia*), disease, brand, or Vaidya.
- Expects real-time stock status (*In Stock*, *Only N left*, *Out of Stock*), accurate prices with gateway fee transparency, smooth wishlist & recently viewed recall, and full recovery if network drops.
- Requires sign-in/sign-up only when placing an order, managing saved cloud wishlists, tracking orders, or submitting reviews.

### B. Ayurvedic Vendor / Vaidya / Manufacturer
- Registers a clinic/organization with license credentials (`approvalStatus = pending`).
- Lists medicines with complete Ayurvedic metadata: `brandName`, `symptoms`, `diseases`, `usageInstructions`, `ingredients`, `dosage`, `doshaSuitability`, `category`, `priceInr`, `stockQty`, and `unitLabel`.
- Must clearly see **why** a listing or clinic was rejected/suspended (`moderationNote`), receive low-stock warnings, attach courier/tracking details when dispatching orders, and monitor exact payable (`+`) or recoverable (`-`) financial balances.

### C. Platform Administrator
- Governs marketplace integrity from desktop web only.
- Approves, rejects, or suspends vendors and medicines with mandatory written reasons.
- Dynamically configures enabled payment gateways (UPI/Cards, International, Wallets, NetBanking, COD) without requiring mobile app releases.
- Reconciles vendor payments, records bank/UPI UTR transfers, enforces payout holds on negative balances, deducts customer refund chargebacks, and exports reconciliation reports.

---

## 4. End-to-End Critical User Journeys

1. **Guest Discovery → First Order**
   - Launch directly into open Storefront (no login wall).
   - Search by symptom/disease/brand/Vaidya or tap quick-filter chips; inspect matched-field badges.
   - Toggle wishlist heart and browse *Recently Viewed* strip; add in-stock items (clamped to live `stockQty`) to guest cart.
   - Tap Checkout → split **Sign In / Sign Up** screen → complete Google Sign-In (or future `ayurbot-backend` Email OTP) → complete required customer profile details (`firstName`, `lastName`, `phone`, `address`, `city`, `state`, `country`, `pincode`).
   - Guest cart and guest wishlist merge automatically after re-checking live medicine approval and stock; any adjusted or removed items are communicated clearly.

2. **Checkout, Atomic Stock Check & Order Tracking**
   - Every cart line displays live stock validation; out-of-stock lines block checkout or prompt adjustment.
   - Recipient name, valid 10–15 digit phone, and complete shipping address are validated before submission.
   - Order submission executes inside an atomic transaction checking live `stockQty`, decrementing inventory, recording subtotal + gateway fee + total + shipping address, and preserving the cart on failure with retry.
   - Order cards display a price-breakdown invoice, shipping address, courier name, tracking ID, and dispatch note.

3. **Dual Photo-Attached Reviews (Medicines & Sellers)**
   - Eligible strictly on delivered/completed orders (never cancelled orders).
   - Customers rate **both** the medicine and the seller/Vaidya (1–5 stars + written review) and optionally attach up to **3 compressed photos** via the zero-permission **Android Photo Picker**.
   - Medicine & seller detail sheets display a *"With Photos"* filter pill and zoomable full-screen image preview.
   - Vendors reply via the Vendor Web Portal; Admins moderate text/photos with mandatory `moderationNote` and audit trail.

4. **Offline & Error Recovery**
   - A subtle, animated top banner alerts users whenever device connectivity drops and clears automatically on reconnection.
   - Every failed data screen presents an explicit error message and a working **Retry** button that restarts live data streams.

5. **Vendor Moderation & Fulfillment Loop**
   - New clinics and new/edited medicines start as `pending` until Admin approval.
   - Rejected or suspended items show Admin's `moderationNote` to the vendor so issues can be fixed and resubmitted.
   - Multi-clinic owners can switch clinics without signing out.
   - Orders advance cleanly through `Placed → Confirmed → Packed → Shipped → Out for Delivery → Delivered`, allowing courier name, tracking ID, and dispatch note entry.

6. **Vendor Financial Ledger & Admin Settlements**
   - Every sale, platform commission, gateway fee, tax deduction, refund chargeback, manual adjustment, and payout posts as an immutable append-only ledger entry.
   - Balances classify vendors automatically: **Positive (`Transfer Due`)**, **Negative (`Recovery Due` / auto payout hold)**, or **Zero (`Settled`)**.
   - Admin exports CSV/PDF reconciliation reports and executes UTR-tracked transfers with mandatory reason notes and idempotency keys.

---

## 5. Strict Search Specification

- Matches against: `name`, `brandName`, `vendorName`, `symptoms`, `diseases`, `description`, `usageInstructions`, `dosage`, `ingredients`, `category`, and `doshaSuitability`.
- Uses **word-boundary prefix matching** with **strict AND logic** across multi-word queries (eliminating false substring hits).
- Ranks exact title/brand matches above symptom/disease matches, then description/ingredients matches.
- Displays matched-field pill badges on search result cards and quick symptom suggestion chips.
- Never surfaces unapproved (`pending`/`rejected`) medicines or unapproved vendor listings to customers or guests.

---

## 6. Non-Negotiable Product & Engineering Invariants

1. **No Login Wall for Browsing**: Catalog, search, categories, dosha filters, and public reviews work without sign-in.
2. **Real Auth Only**: Live mobile auth uses Google Sign-In via Jetpack Credential Manager until `ayurbot-backend` Email OTP is live. Never call `signInAnonymously()`, `signInWithEmailAndPassword()`, or `createUserWithEmailAndPassword()` in the Android client; never fake/simulate OTP codes.
3. **Zero Broad Storage Permissions**: Photo reviews use the zero-permission Android Photo Picker only (Google Play policy compliant).
4. **No Mobile Admin UI**: All Admin moderation, user management, payment gateway toggles, and financial settlements stay web-only.
5. **No Hardcoded Secrets**: API keys, SMTP credentials, webhook secrets, and payment secret keys live strictly server-side in `ayurbot-backend` (or AI Studio Secrets / `BuildConfig` for public client keys).
6. **Accessible & Clean Design**: Obsidian & Champagne Luxe M3 light/dark themes, 48dp minimum touch targets, Playfair Display / Plus Jakarta Sans / JetBrains Mono bundled locally, WCAG AA contrast, and `en-IN` INR formatting.
