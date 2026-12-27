# Ayurbot — Production Roadmap, NFRs & QA Plan

> **Scope**: End-to-end delivery from current Android MVP to full production launch across the Android repo and the standalone **`ayurbot-backend`** repo.
> **Last Updated**: 2026-12-25

> **Status note**: The targets below are not a production-readiness claim. The
> current implementation is a local Laravel 12 + Flutter pilot; it is not
> deployed and does not include customer auth/OTP, checkout, or payments.

---

## 1. Phased Delivery Roadmap

### Phase A — Android UX Polish, Trust & Quality Hygiene *(Current Repo)*
- [x] **Obsidian & Champagne Luxe** modern e-commerce theme (light & dark modes, crisp alabaster canvas, white hairline product cards, obsidian primary controls, brushed champagne-gold accents, matching launcher icon).
- [x] Open Guest Storefront without login wall + guest cart sync on sign-in.
- [x] Strict multi-field Ayurvedic search engine (`MedicineSearchEngine`) + unit tests.
- [x] Split two-tab Sign In / Sign Up UI keeping Google Sign-In live and honest Email OTP pending notice.
- [ ] Live stock badges (*In Stock / Low Stock / Out of Stock*), disabled purchase buttons at `0`, quantity clamping to `stockQty`.
- [ ] Atomic Firestore checkout transaction checking & decrementing `stockQty`, plus phone/address validation & invoice breakdown.
- [ ] Restricting *Rate Medicine / Rate Seller* strictly to delivered/completed orders (never cancelled).
- [ ] Zero-permission **Android Photo Picker** review photo attachments (up to 3 compressed EXIF-stripped images) + *"With Photos"* filter & zoomable preview.
- [ ] Connectivity observer, animated offline banner, and working **Retry** actions on all error states.
- [ ] Wishlist (guest in-memory + signed-in cloud `/users/{uid}/wishlist/{medId}`) & Recently Viewed strip.
- [ ] Vendor Portal upgrades: low-stock indicators, courier/tracking/dispatch note dialog, `moderationNote` display, multi-clinic switcher.
- [ ] Material 3 deprecation cleanup (`SecondaryTabRow`, `PrimaryScrollableTabRow`, `topAppBarColors`, `Icons.AutoMirrored.Rounded.Login`, `Locale.forLanguageTag("en-IN")`).
- [ ] Firestore rules update + emulator rules test suite + JVM unit tests.

### Phase B — Backend & Flutter Regional-Commerce Pilot *(In Progress)*
- [x] Scaffold the local Laravel 12 API with MySQL/SQLite migrations and role-protected seller/admin routes.
- [x] Implement paginated public medicine and explicitly credential-reviewed Vaidya directories.
- [x] Implement consent-based appointment requests that do not collect symptoms or medical history.
- [x] Add local-only demo medicines and a clearly unverified, non-bookable demo Vaidya; hide demo records outside local/testing.
- [x] Build the standalone Flutter customer app for catalog browsing, medicine details, Vaidya discovery, and appointment requests.
- [x] Validate API and app with backend feature tests, Flutter analyze/tests, and an Android debug build.
- [ ] Implement real customer authentication and Email OTP per `AUTH_AND_OTP_SPEC.md`; the current API has no auth issuance or OTP endpoints.
- [ ] Define production Vaidya/seller onboarding, credential evidence handling, admin operations, and approved real catalog data.
- [ ] Implement production hosting, TLS, backups, monitoring, deployment automation, and security review.
- [ ] Build order/cart/review APIs, seller/admin React portals, payment integration, and async media/export pipelines.

### Phase C — React Web Portals (`ayurbot-backend/web`)
- Build shared **Obsidian & Champagne Luxe** React component library (tables, KPI cards, status pills, modals, charts, auth shell).
- Ship **Seller Web Portal (`/seller/*`)**: clinic/doc uploads, bulk CSV/Excel import & export, full inventory matrix, printable packing slips, review replies, read-only balance ledger & UTR payout history.
- Ship **Admin Web Dashboard (`/admin/*`)**: analytics, vendor & medicine approval queues with mandatory `moderation_note`, order monitor, user directory, dynamic payment gateway config, review & photo moderation, audit log viewer.

### Phase D — Vendor Settlements, Live Payments & Launch
- Enable **Admin Vendor Payments & Balance Reports** (`/admin/reports/vendor-balances`):
  - Positive (*Transfer Due*), Negative (*Recovery Due* / automatic payout hold), *On Hold*, *Settled*.
  - UTR-tracked payouts, refund chargeback debits, manual credit/debit adjustments, maker-checker threshold for high-value payouts, queued CSV/PDF reconciliation exports.
- Integrate live Razorpay / UPI / Stripe SDK + server-side HMAC webhook verification (zero secret keys on mobile/web).
- Run load tests, security penetration review, Play Store Data Safety & DPDP Act compliance review, R8/ProGuard shrinking, and staged rollout (5% → 25% → 100%).

---

## 2. Non-Functional Requirements (NFR) Matrix

| Category | Target / SLA | Enforcement & Verification |
| :--- | :--- | :--- |
| **Security & Tenant Isolation** | Zero cross-user, cross-vendor, or privilege-escalation vulnerabilities; TLS 1.3 + HSTS everywhere | Zero-trust Firestore rules tested on emulator; Laravel Sanctum + Policy checks by `role` & `vendor_id`; strict CORS allowlist; parameterized queries; OWASP API Top 10 validation; masked/encrypted vendor bank & UPI fields; HMAC webhook signature checks. |
| **Auth & Abuse Protection** | Brute-force & OTP-spam resistant; immutable auditability | 6-digit hashed OTPs (10-min TTL, max 5 attempts, cooldown + IP/email rate limiting); Argon2id password hashing; revocable Sanctum tokens; optional maker-checker payout threshold; append-only `audit_logs` on every moderation, gateway, refund, payout, and adjustment action. |
| **Performance & Latency** | Cached catalog read p95 `< 250 ms`; checkout/write p95 `< 600 ms`; smooth 60/120 fps Compose UI; search debounce `~250 ms` | Cursor-based pagination everywhere; DB indexes (`vendor_id`, `approval_status`, `category`, `dosha`, FTS); Redis caching for catalog & active gateways; Coil caching with sized thumbnails; R8 release shrinking. |
| **Scalability & Async Jobs** | Zero request timeouts during bulk CSV imports, photo bursts, or report exports | Queue workers (Laravel Horizon/Redis) for Email OTPs, order alerts, CSV imports, EXIF-stripping + thumbnailing, invoice PDFs, and CSV/PDF settlement exports; dead-letter retry queues. |
| **Reliability & DR** | `99.9%` API uptime target; `RPO <= 15 min`, `RTO <= 1 hr`; zero duplicate orders/payouts | `Idempotency-Key` headers on checkout, payments, refunds & payouts; ACID `SELECT ... FOR UPDATE` row locking; automated daily backups + point-in-time recovery; Android offline banner, local cached browsing, exponential backoff & Retry buttons. |
| **Observability** | Mean time to detect `< 5 min` | Structured JSON logs with `request_id` correlation; `/health` and `/ready` probes; Crashlytics/Sentry for Android crashes & ANRs; alerts on API p95 latency, 5xx spikes, and queue backlog depth. |
| **Maintainability** | Files ideally `< 500` lines; deterministic builds; backward-compatible API | `/api/v1` + OpenAPI 3.1 contract; clean Repository seam; CI gates running unit tests, rules tests, static analysis, and build checks on every PR. |
| **Accessibility, i18n & Legal** | WCAG AA contrast (light & dark); `48dp` min touch targets; India DPDP & Google Play Policy compliant | Externalized strings (English ready for Hindi/regional Indian locales); `Locale.forLanguageTag("en-IN")` INR formatting; TalkBack content descriptions; dynamic font scaling; zero broad storage permissions (Photo Picker only); GST invoice fields; self-service account deletion/data export. |

---

## 3. QA Acceptance Matrix

| Area | Must-Pass Test Scenarios | Verification Method |
| :--- | :--- | :--- |
| **Search** | Exact title/brand hit, symptom/disease match, Vaidya name match, strict multi-word AND, zero false substring hits, no pending/rejected leaks | JVM Unit Tests (`MedicineSearchEngineTest`) + Emulator |
| **Vaidya Trust & Demo Data** | Only reviewed credentials are treated as verified; local demo profile is labeled unverified, not bookable, and hidden outside local/testing | Laravel Feature Tests + Flutter API/widget tests |
| **Stock & Checkout** | Zero-stock disables *Add/Buy Now*; qty clamped to `stockQty`; guest cart merge drops/clamps stale items with notice; concurrent order race fails cleanly without negative stock; cart preserved on failed order | JVM Unit Tests + Firestore Rules & Txn Tests |
| **Dual Photo Reviews** | Rating blocked on cancelled/undelivered orders; Photo Picker allows 0–3 images without storage permission; compression caps size; *"With Photos"* filter works; full-screen viewer opens cleanly | Manual Emulator + Unit Tests + Rules Tests |
| **Offline & Recovery** | Airplane mode shows offline banner without crash; restoring network dismisses banner; error state shows working *Retry* button restarting snapshot listeners | Manual Emulator |
| **Vendor Moderation** | New vendor/medicine starts `pending`; vendor edit flips medicine back to `pending`; rejected item displays `moderationNote`; multi-clinic switcher scopes catalog properly | Firestore Rules Tests + Manual |
| **Vendor Ledger & Payouts** | Positive balance enables payout; negative balance triggers *Recovery Due* and blocks payout; duplicate `Idempotency-Key` never double-pays; manual adjustment requires reason & writes `audit_logs` | Laravel Feature Tests (Phase B/D) |
| **Security Rules & Hygiene** | Unauthorized reads/writes denied; users cannot self-promote to `admin`; prohibited auth calls grep clean; `compile_applet` passes | Emulator (`node --test firestore.test.js`) + CI grep |

---

## 4. Release Readiness Checklist

- [ ] Release keystore safely stored outside git; `isMinifyEnabled = true` verified with ProGuard keep rules for models & Firebase.
- [ ] All staging/dev URLs, debug logs, and test payment keys stripped from release flavor.
- [ ] Google Play Data Safety form accurately declares: name, email, phone, address, purchase history, optional review photos (Photo Picker), and account deletion URL.
- [ ] Privacy Policy, Terms of Service, AYUSH disclaimer, and Return/Refund Policy live at `ayurbot.in`.
- [ ] Backup restoration drill completed once on staging before launching real vendor settlements.
