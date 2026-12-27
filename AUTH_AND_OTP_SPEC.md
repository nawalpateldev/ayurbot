# Ayurbot — Authentication & Email OTP Specification

> **Status**: Mobile split **Sign In / Sign Up** UI and live **Google Sign-In** (Jetpack Credential Manager) are active today. **Firebase App Check** protects Firestore & Firebase AI Logic requests (`reCAPTCHA Enterprise` in release, Debug provider in debug). Email/Password and **Email OTP** flows await deployment of the standalone **`ayurbot-backend`** Laravel API + mail queue (SMTP / SendGrid / Resend).  
> **Honesty Rule**: The mobile client must **never** fake/simulate OTP codes, call unprovisioned client-side email/password SDKs, call `signInAnonymously()`, or silently redirect Email Sign-Up into Google Sign-In.
> **Sellers App Setup**: Before production release, register `in.ayurbot.sellers` (with debug, upload, and Play App Signing SHA-1/SHA-256) in Firebase Console and place its `google-services.json` under `sellers/`.

---

## 1. Split Mobile Authentication UX

### Tab 1: **Sign In**
- **Email / Username + Password** fields + *Sign In* button (connects to `POST /api/v1/auth/login` when `ayurbot-backend` is live; validates and shows honest pending-backend notice until then).
- Divider: *"OR"*
- **Sign in with Google** (live today via Jetpack Credential Manager + Firebase Auth).

### Tab 2: **Sign Up**
- Required basic details: **First Name**, **Last Name**, **Mobile Number** (10–15 digits), **Email Address**.
- **Send OTP & Sign Up** button (validates all inputs strictly; connects to `POST /api/v1/auth/otp/request` and navigates to the **6-digit OTP Verification Screen** once `ayurbot-backend` is live; shows honest pending-backend notice until then without redirecting to Google).
- Divider: *"OR"*
- **Sign up with Google** (live today; followed by mandatory **Complete Profile & Delivery Address** screen capturing `firstName`, `lastName`, `phone`, `address`, `city`, `state`, `country`, `pincode`).

### OTP Verification Screen *(Activated with `ayurbot-backend`)*
- Masked email reminder (`r***@example.com`).
- 6-digit monospaced (`JetBrains Mono`) numeric input supporting paste & SMS/clipboard autofill.
- Password creation field (min 10 chars, mixed case + digit + symbol) if the user wants email+password login afterwards.
- Live countdown timer (resend enabled after **60 seconds**; max 5 resends/hour).
- Clear inline error states: *Incorrect code (N attempts left)*, *Code expired — resend*, *Too many attempts — try again in 15 min*.

---

## 2. Backend Email OTP Lifecycle (`ayurbot-backend`)

```text
  Android App                   Laravel API (/api/v1)            Mail Queue (Horizon / SMTP)
       │                                  │                                  │
       ├── POST /auth/otp/request ───────►│ Validate email/phone/name        │
       │   {first_name, last_name,        │ Check IP + email rate limits     │
       │    phone, email, purpose}        │ Generate CSPRNG 6-digit code     │
       │                                  │ Hash with HMAC-SHA256 + pepper   │
       │                                  │ Store in email_otps (10m TTL)    │
       │                                  │ Encrypt pending signup payload   │
       │                                  ├── dispatch transactional email ─►│
       │◄─ 202 Accepted ──────────────────┤                                  ▼
       │   {challenge_id, expires_in:600, │                           [User Inbox]
       │    resend_after:60}              │                           [6-digit OTP]
       │                                  │
       ├── POST /auth/otp/verify ────────►│ Lock row (SELECT ... FOR UPDATE)
       │   {challenge_id, otp, password?} │ Reject if expired / consumed / attempts >= 5
       │                                  │ Constant-time hash compare (`hash_equals`)
       │                                  │ Mark consumed_at = now()
       │                                  │ Create/verify user (Argon2id password)
       │                                  │ Revoke stale challenge rows for email
       │◄─ 200 OK ────────────────────────┤
       │   {token, user, needs_address}   │
```

---

## 3. Cryptographic & Abuse-Protection Rules

| Control | Standard |
| :--- | :--- |
| **OTP Generation** | `random_int(0, 999999)` zero-padded to 6 digits (CSPRNG; never `rand()`/`mt_rand()`). |
| **OTP Storage** | Stored strictly as `hash_hmac('sha256', $otp, config('app.otp_pepper'))` — plaintext OTPs are never logged or stored. |
| **TTL & Attempts** | **10 minutes** expiry; maximum **5 wrong attempts** per challenge before hard lock. |
| **Constant-Time Compare** | Always verify using `hash_equals()` to prevent timing side-channels. |
| **Rate Limiting** | Max **1 request / 60s** per email; max **5 requests / hour** per email; max **15 requests / hour** per IP hash. |
| **Password Hashing** | **Argon2id** (`PASSWORD_ARGON2ID`) via Laravel's native hashing driver; min 10 characters; reject common breached passwords. |
| **Session Tokens** | Laravel Sanctum personal access tokens (mobile) with explicit scopes & expiration/rotation; `HttpOnly; Secure; SameSite=Lax` cookies for `/seller/*` and `/admin/*` web portals. |
| **Account Enumeration** | On login/forgot-password, return generic messages (*"Invalid credentials"*, *"If an account exists, a code was sent"*). |
| **Email Provider** | Transactional SMTP / Amazon SES / SendGrid / Resend with SPF, DKIM, and DMARC configured on `ayurbot.in`. |

---

## 4. Google Sign-In Account Linking Strategy

1. Mobile sends the verified Google ID Token to `POST /api/v1/auth/google`.
2. Laravel verifies signature, `aud` (Web Client ID), `iss`, and `exp` via Google's public keys (`email_verified == true` required).
3. Lookup order:
   - Match by `google_sub` → sign in immediately.
   - Else match by verified `email` → **link** `google_sub` to existing OTP/password user (preserving order history, wishlist, and vendor clinics!), require zero duplicate accounts.
   - Else create new `users` row with `profile_completed = false` (mobile navigates to *Complete Profile & Delivery Address* before ordering).
4. **Admin Bootstrap**: Admin roles (`admin`, `finance_admin`, `super_admin`) are **never** assignable via mobile Sign-Up endpoints—only via explicit server-side seeding or existing `super_admin` action on `/admin/*`.

---

## 5. Mobile Error-Code Contract

| HTTP Status | `error.code` | Mobile UX Handling |
| :--- | :--- | :--- |
| `400` / `422` | `VALIDATION_ERROR` | Highlight inline field errors from `error.fields` map. |
| `401` | `INVALID_CREDENTIALS` | Show *"Incorrect email or password."* |
| `401` | `OTP_INVALID` | Show *"Incorrect code. {remaining} attempt(s) left."* |
| `410` | `OTP_EXPIRED` | Prompt one-tap *Resend OTP*. |
| `423` | `OTP_LOCKED` | Disable verify button; show cooldown countdown. |
| `429` | `RATE_LIMITED` | Show *Retry-After* countdown before re-enabling button. |
| `403` | `ACCOUNT_SUSPENDED` | Sign out locally and show support contact notice. |
| `503` | `MAIL_PROVIDER_UNAVAILABLE` | Offer retry + Google Sign-In fallback clearly without silent redirect. |

---

## 6. Rollout Checklist (Switching Mobile to Live OTP)

1. Deploy `ayurbot-backend` staging API with Mailpit/SendGrid sandbox and verified SPF/DKIM on `ayurbot.in`.
2. Verify all OTP edge cases (expiry, 5-attempt lock, resend cooldown, Google-to-OTP account linking, rate limits).
3. Set `AUTH_API_BASE_URL` and `ENABLE_EMAIL_OTP=true` via build configuration / AI Studio Secrets (no private secrets on device).
4. Swap `AuthScreen` pending-notice branch to call `AuthApiAdapter.requestOtp()` → navigate to `OtpVerificationScreen` → `AuthApiAdapter.verifyOtp()`.
5. Store returned Sanctum token securely in **Android Keystore–encrypted storage**; clear completely on sign-out and `401` revocation.
6. Confirm zero `signInAnonymously()` / `signInWithEmailAndPassword()` calls remain anywhere in the Android app.
