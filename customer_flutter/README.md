# Ayurbot Customer (Flutter)

Standalone Material 3 customer app for public regional medicine discovery,
credential-verified Vaidya discovery, and appointment requests. It does not
include seller tools, consultation chat or diagnosis, checkout, or payments.

## Run

```sh
flutter pub get
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8000/api/v1
```

`API_BASE_URL` is the base path before the endpoint paths below. The default
`http://10.0.2.2:8000/api/v1` targets a local server from an Android emulator;
use your reachable HTTPS URL on a device or in production. Catalog and
practitioner browsing are public and do not require sign-in.

## API contract

The app uses `package:http` and expects the Laravel API under `/api/v1`.
Failures are shown with retry; the app contains no sample-data fallback.

### `GET /catalog/medicines?query=&region=`

The API returns a Laravel paginated response with medicine entries under
`data`. Entries include `id`, `name`, `brand`, `category`, `description`,
`ingredients`, `price_paise`, and seller details (`id`, `name`, `region`).
The app converts paise to rupees and displays seller/region data.

### `GET /catalog/vaidhyas?region=&language=`

The API returns a Laravel paginated response with entries under `data`.
Entries include `id`, `name`, `specialty`, `region`,
`consultation_languages`, and `credential_status`. The app displays a
practitioner only when the credential-specific status is `approved` (or an
explicit positive credential-verification field is present); seller approval
alone is not treated as credential review. In local/testing only, the API may
also return profiles with `is_demo: true`; these are labeled
`DEMO - NOT VERIFIED` and cannot receive appointment requests.

### `POST /consultation-requests`

JSON request:

```json
{
  "vaidhya_id": 21,
  "full_name": "Anu Rao",
  "phone": "+91 98765 43210",
  "preferred_language": "English",
  "preferred_time": "2027-01-04T10:00:00.000Z",
  "consent": true
}
```

The API returns `201` with an id and `pending` status. A successful response
means the request was accepted, not that the appointment is confirmed. The app
sends no health history.

## Checks

```sh
flutter analyze
flutter test
```
