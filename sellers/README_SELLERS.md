# Ayurbot Sellers (`in.ayurbot.sellers`)

Standalone seller/clinic Android application sharing domain models, Firestore repository, auth flows, and Obsidian & Champagne Luxe theme with the Customer app via `:core`.

## Module Architecture
- **`:core`** — Shared models (`Seller`, `Medicine`, `OrderRecord`, `Review`), `AyurbotRepository` (mapping clean Kotlin `Seller`/`seller*` names to existing Firestore `vendors`/`vendor*` fields for zero-downtime compatibility), `AuthScreen`, `CompleteProfileScreen`, `AyurbotTheme`, and shared images/fonts.
- **`:app`** — Customer shopping app (`com.aistudio.ayurbot.krmvxa`).
- **`:sellers`** — Standalone **Ayurbot Sellers** app (`in.ayurbot.sellers`) for Clinics/Vaidhyas, Organizations, and Manufacturers.

> Note: Admin moderation & payment gateway configuration remain **web-only** in `ayurbot-backend`.

## Firebase Setup (Required for Auth & Live Data)
1. Open the **Firebase Console** for project `gen-lang-client-0464644656`.
2. Add an Android app with package name **`in.ayurbot.sellers`**.
3. Add SHA-1 and SHA-256 fingerprints for:
   - Your local debug keystore (`debug.keystore`)
   - Your upload keystore
   - Your Play App Signing key (from Google Play Console after creating the app)
4. Download the updated `google-services.json` and place it at:
   ```
   sellers/google-services.json
   ```
5. Rebuild `:sellers` (`./gradlew :sellers:assembleDebug` or `:sellers:bundleRelease`).

## Optional Release Signing Environment Variables
The `:sellers` module reads these environment variables (falling back to the root `KEYSTORE_PATH`/`STORE_PASSWORD`/`KEY_PASSWORD` if unset):
- `SELLERS_KEYSTORE_PATH`
- `SELLERS_STORE_PASSWORD`
- `SELLERS_KEY_ALIAS` (defaults to `upload`)
- `SELLERS_KEY_PASSWORD`

## Firestore Compatibility
Existing Firestore collection and field names remain unchanged (`vendors`, `vendorId`, `vendorOwnerUid`, `vendorName`, `vendorType`, `vendorApprovalStatus`, `role: "vendor"`, `targetType: "vendor"`). All Kotlin mapping happens inside `:core`'s `AyurbotRepository`.
