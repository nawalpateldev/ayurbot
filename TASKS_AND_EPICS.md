# Ayurbot — Epics & Tasks Tracker

> **Last Updated**: 2026-12-27  
> **Companion Specs**: `PROJECT_GOALS.md` · `BACKEND_ARCHITECTURE.md` · `PRODUCTION_ROADMAP.md` · `AUTH_AND_OTP_SPEC.md`

---

## Epic 1 — Foundation, Theme & Documentation
- [x] Replace muted green/parchment theme with **Obsidian & Champagne Luxe** light & dark Material 3 palette.
- [x] Update launcher icon background and remove hardcoded green overlays across Auth, Storefront & App Shells.
- [x] Write `PROJECT_GOALS.md`.
- [x] Write `BACKEND_ARCHITECTURE.md` (standalone `ayurbot-backend` repo: Laravel API + React `/seller/*` & `/admin/*` portals + ledger/settlements/refunds).
- [x] Write `PRODUCTION_ROADMAP.md` (phased rollout + full NFR SLA/SLO matrix + QA matrix).
- [x] Write `AUTH_AND_OTP_SPEC.md` (Email OTP lifecycle + Argon2id + Google linking + error codes).

## Epic 2 — Connectivity, Offline Banner & Error Recovery *(Done)*
- [x] Build `NetworkMonitor` (`ConnectivityManager` + `NetworkCallback`) and animated `OfflineBanner`.
- [x] Mount `OfflineBanner` inside both `AppShell` and `GuestAppShell`.
- [x] Add `retryTick` stream-restart trigger inside `AyurbotViewModel` and `GuestStorefrontViewModel`.
- [x] Add explicit **Retry** button on `EmptyStatePanel` / error screens across Storefront, Cart, Orders, and Vendor Portal.

## Epic 3 — Live Stock Validation & Atomic Checkout *(Done)*
- [x] Add stock helpers (`LOW_STOCK_THRESHOLD`, `isOutOfStock`, `isLowStock`, `maxOrderableQty`), phone format validator, and `OrderStatus.canBeReviewed()` to `AyurbotModels`.
- [x] Display *In Stock / Only N left / Out of Stock* badges on Storefront cards & detail sheet; disable *Add / Buy Now* at `0`.
- [x] Clamp cart quantities strictly to `medicine.stockQty` in guest cart, authenticated cart, and guest-cart merge (with clear adjustment notice).
- [x] Convert `placeOrdersFromCart` to atomic Firestore `runTransaction` verifying live stock & decrementing `stockQty`.
- [x] Validate recipient phone format (10–15 digits) and delivery address in `CartCheckoutScreen`; keep cart intact on error with inline retry.

## Epic 4 — Wishlist & Recently Viewed *(Done)*
- [x] Add `WishlistItem` model and `/users/{uid}/wishlist/{medicineId}` Firestore stream + toggle methods + guest wishlist/merge.
- [x] Add `recentlyViewedIds` bounded strip (last 12) on guest & signed-in storefronts.
- [x] Add `48dp` heart toggle button on Storefront product cards and detail sheet + *Saved* quick filter chip.

## Epic 5 — Dual Photo-Attached Reviews (Medicines & Sellers) *(Done)*
- [x] Build `ReviewPhotoHelper` using zero-permission **Android Photo Picker** (`PickMultipleVisualMedia(3)`), EXIF-free JPEG compression, `ReviewPhotoStrip`, and zoomable `ReviewPhotoGalleryDialog`.
- [x] Wire optional photo attachment (0–3 images) into `WriteReviewDialog` and `submitReview`.
- [x] Restrict *Rate Medicine* & *Rate Seller* strictly to `DELIVERED` orders (never `CANCELLED` or pending) and add expandable invoice breakdown + courier/tracking display on `OrdersScreen`.
- [x] Add *"With Photos"* filter chip and photo thumbnails on both medicine detail sheet and seller review tab.

## Epic 6 — Vendor Portal Upgrades *(Done)*
- [x] Display `moderationNote` banner on rejected/suspended clinics and medicines.
- [x] Highlight low-stock (`1..5`) and out-of-stock (`0`) medicines + *Low Stock* filter chip on Vendor `Meds` tab.
- [x] Add courier name, tracking ID, and dispatch note dialog when advancing order status.
- [x] Add clinic/vendor switcher when a vendor owns multiple clinics.

## Epic 7 — Material 3 Deprecation Cleanup & Quality Hygiene *(Done)*
- [x] Replace `TabRow` → `SecondaryTabRow` (`StorefrontScreen`).
- [x] Replace `ScrollableTabRow` → `PrimaryScrollableTabRow` (`VendorPortalScreen`).
- [x] Replace `TopAppBarDefaults.centerAlignedTopAppBarColors` → `TopAppBarDefaults.topAppBarColors` (`AppShell`, `GuestAppShell`).
- [x] Replace `Icons.Rounded.Login` → `Icons.AutoMirrored.Rounded.Login` (`GuestAppShell`).
- [x] Replace `Locale("en", "IN")` → `Locale.forLanguageTag("en-IN")` (`CommonComponents`).
- [x] Clean unused imports in `AuthScreen` and unused parameter in `AuthForms`.

## Epic 8 — Sample Catalog, Security Rules, Unit Tests & Verification *(Done)*
- [x] Add `AyurbotSampleData` preview fallback (4 users, 4 approved vendors, 10 medicines incl. low/out-of-stock, medicine & seller reviews, 3 sandbox gateways) with in-memory `sample_` interaction support and *PREVIEW CATALOG* badge.
- [x] Update `firestore.rules` and `firebase-blueprint.json` for `wishlist`, review `photoUrls`, vendor `moderationNote`, order `courierName`/`trackingId`/`dispatchNote`, and atomic stock decrement.
- [x] Extend `firestore.test.js` and run on local Firestore emulator.
- [x] Add JVM unit tests (`StockValidationTest`, `CustomerProfileValidationTest`, `PaymentGatewayRegistryTest`) alongside `MedicineSearchEngineTest`.
- [x] Run prohibited-pattern scan + `compile_applet` + deploy updated Firestore rules.

## Epic 9 — Separate Repo `ayurbot-backend` *(Scaffolded using `seller/` — Composer reserves `vendor/`)*
- [x] Scaffold `ayurbot-backend/` folder layout (Laravel 11+ API, `seller/` modules, double-entry `seller_ledger_entries`, sample seeder, React `/seller/*` & `/admin/*`, Docker Compose).
- [ ] Move `ayurbot-backend/` into its own GitHub repository, run `composer install` / `php artisan migrate --seed`, and deploy.
- [ ] Complete live Email OTP mail driver (`AUTH_AND_OTP_SPEC.md`), Razorpay/Stripe webhooks, and S3 EXIF-stripping media worker.
- [ ] Connect Android Retrofit/Ktor data source once `api.ayurbot.in` is deployed.

## Epic 10 — Multi-Module Split (`:core`, `:app`, `:sellers`) & `Seller` Rename *(Done)*
- [x] Restructure repository into shared `:core` library, Customer `:app` (`com.aistudio.ayurbot.krmvxa`), and standalone **Ayurbot Sellers** `:sellers` (`in.ayurbot.sellers`).
- [x] Generate custom adaptive launcher icon for **Ayurbot Sellers** (`#BF9040` background, density PNG mipmaps, adaptive XMLs).
- [x] Rename Kotlin models, repository APIs, search labels, UI copy, and tests from `Vendor`/`Partner` to `Seller`/`Sellers` while keeping Firestore wire keys (`vendors`, `vendorId`, `vendorOwnerUid`, `vendorName`, `vendorType`, `vendorApprovalStatus`, `role: "vendor"`, `targetType: "vendor"`) unchanged for full compatibility.
- [x] Streamline `:app` to Customer-only (4 tabs + *"Sell on Ayurbot"* launcher to `in.ayurbot.sellers`) and build 5-tab `:sellers` app (**Clinics**, **Medicines**, **Orders**, **Reviews**, **Account**).
- [ ] Register `in.ayurbot.sellers` (with debug, upload, and Play App Signing SHA-1/SHA-256) in Firebase Console and drop `google-services.json` into `sellers/`.

## Epic 11 — Ayurbot 2.0: AI Prakriti, Tele-Consults, DMRA & Bilingual UX *(Done)*
- [x] Provision **Firebase AI Logic** + **App Check** (`core/security/AppCheckInit.kt`, `recaptcha_site_key` in `:core` `firebase_applet_config.xml`, removed unused `GEMINI_API_KEY` comment from `.env.example`).
- [x] Build bilingual **English / Hindi** string layer (`AppLanguage.kt`, `LanguageTogglePill`, `users.preferredLang` persistence) across `:app` and `:sellers`.
- [x] Build **DMRA 1954 Compliance Engine** (`DmraComplianceEngine.kt`) with EN/Hinglish/HI hard-block & warning checks, mandatory Seller checkbox, and *"DMRA Screened"* / *"Wellness Support • Traditional Use"* badges.
- [x] Build provider-agnostic **AI Prakriti Quiz & Streaming Wellness Assistant** (`AiProvider.kt`, pure-Kotlin `AyurbotAiService.kt` + `PrakritiJsonParser`, swappable `FirebaseAiTextProvider.kt`, `AiWellnessViewModel.kt`, `AiWellnessScreen.kt`) with neutral `AiJsonSchema`, `gemini-4-hydrogen` + `gemini-3.5-flash-lite` fallback, real error/retry states, and persistent non-diagnostic disclaimers.
- [x] Build **Tele-Consultations & E-Prescriptions** (`ConsultScreen.kt`, `SellerConsultsTab.kt`, atomic *"Add All Rx Items to Cart"* validation, HTTPS-only meeting links).
- [x] Expand Customer `:app` bottom nav to 5 tabs (**Shop · AI Quiz · Consult · Cart · Account**) and `:sellers` to 5 tabs (**Clinics · Medicines · Consults · Orders · Account**).
- [x] Update & deploy `firestore.rules` (strict owner/seller scoping, approved-vendor verification on booking, and consultation-to-prescription party checks for `prakriti_assessments`, `consultations`, `prescriptions`) + sync `firebase-blueprint.json` + extend `firestore.test.js`.
- [x] Add JVM unit tests (`DmraComplianceEngineTest`, `ConsultationAndLanguageTest`, `AyurbotAiServiceTest`).
- [x] Sync all 5 root documentation files (`PROJECT_GOALS.md`, `PRODUCTION_ROADMAP.md`, `BACKEND_ARCHITECTURE.md`, `AUTH_AND_OTP_SPEC.md`, `TASKS_AND_EPICS.md`).
- [ ] Register `in.ayurbot.sellers` in Firebase Console and drop `sellers/google-services.json` before production release.
