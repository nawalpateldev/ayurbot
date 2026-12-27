# Ayurbot — Epics & Tasks Tracker

> **Last Updated**: 2026-12-25  
> **Companion Specs**: [PROJECT_GOALS.md](./PROJECT_GOALS.md) · [BACKEND_ARCHITECTURE.md](./BACKEND_ARCHITECTURE.md) · [PRODUCTION_ROADMAP.md](./PRODUCTION_ROADMAP.md) · [AUTH_AND_OTP_SPEC.md](./AUTH_AND_OTP_SPEC.md)

---

## Epic 1 — Foundation, Theme & Documentation
- [x] Replace muted green/parchment theme with **Obsidian & Champagne Luxe** light & dark Material 3 palette.
- [x] Update launcher icon background and remove hardcoded green overlays across Auth, Storefront & App Shells.
- [x] Write project specs and keep them together under `docs/`.
- [x] Document the long-term Laravel API, React portals, authentication, ledger, and settlement target architecture.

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

## Epic 9 — Laravel Backend Pilot *(In Progress; repository split/deployment pending)*
- [x] Scaffold Laravel 12 API with MySQL/SQLite migrations and retain seller/admin finance endpoints.
- [x] Implement paginated medicine catalog and explicitly credential-reviewed Vaidya directory.
- [x] Implement consent-based appointment requests without symptom or health-history fields.
- [x] Add local-only sample medicines and a pending demo Vaidya; demo is unverified, non-bookable, and hidden outside local/testing.
- [x] Add credential evidence review with encrypted reference, distinct reviewer, and audit trail.
- [x] Validate with 9 backend feature tests (58 assertions).
- [ ] Implement OTP/login, mail delivery, production seller/Vaidya onboarding, and real credential evidence flow.
- [ ] Build order/cart/review APIs, React seller/admin portals, and production payment processing.
- [ ] Move the backend to its intended standalone repository, deploy it, and complete production security/operations readiness.

## Epic 10 — Multi-Module Split (`:core`, `:app`, `:sellers`) & `Seller` Rename *(Done)*
- [x] Restructure repository into shared `:core` library, Customer `:app` (`com.aistudio.ayurbot.krmvxa`), and standalone **Ayurbot Sellers** `:sellers` (`in.ayurbot.sellers`).
- [x] Generate custom adaptive launcher icon for **Ayurbot Sellers** (`#BF9040` background, density PNG mipmaps, adaptive XMLs).
- [x] Rename Kotlin models, repository APIs, search labels, UI copy, and tests from `Vendor`/`Partner` to `Seller`/`Sellers` while keeping Firestore wire keys (`vendors`, `vendorId`, `vendorOwnerUid`, `vendorName`, `vendorType`, `vendorApprovalStatus`, `role: "vendor"`, `targetType: "vendor"`) unchanged for full compatibility.
- [x] Streamline `:app` to Customer-only (4 tabs + *"Sell on Ayurbot"* launcher to `in.ayurbot.sellers`) and build 5-tab `:sellers` app (**Clinics**, **Medicines**, **Orders**, **Reviews**, **Account**).
- [ ] Register `in.ayurbot.sellers` (with debug, upload, and Play App Signing SHA-1/SHA-256) in Firebase Console and drop `google-services.json` into `sellers/`.

## Epic 11 — Flutter Customer Pilot *(In Progress)*
- [x] Add standalone Flutter Android app in `customer_flutter/` without replacing existing Kotlin apps.
- [x] Implement regional medicine discovery/details, reviewed Vaidya directory, and consent-based appointment requests.
- [x] Integrate the Laravel API contract with explicit error/retry states and no mock-data fallback.
- [x] Label local demo Vaidyas as unverified and disable appointment requests for them.
- [x] Run `flutter analyze`, Flutter tests, and Android debug APK build.
- [ ] Add customer authentication/OTP, cart/checkout, order tracking, and reviews after corresponding backend APIs are designed and implemented.

