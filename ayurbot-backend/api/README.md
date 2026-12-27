# Ayurbot pilot API

Laravel 12 API application for the medicine catalog, credential-reviewed Vaidya directory, and appointment-request intake. The existing seller/admin finance routes remain in `routes/api.php`; payment processing is not implemented.

## Setup

Requires PHP 8.2+, Composer, and MySQL 8+ or SQLite. Install dependencies (`composer install`; on Windows systems without Horizon's `pcntl` and `posix` extensions, use `composer install --ignore-platform-req=ext-pcntl --ignore-platform-req=ext-posix`). Copy `.env.example` to `.env`, set a strong `APP_KEY` with `php artisan key:generate`, and configure the relational database credentials. Then run:

```sh
php artisan migrate
php artisan db:seed
php artisan route:list --path=api
php artisan test
```

For a default XAMPP MySQL installation, use `DB_HOST=127.0.0.1`,
`DB_PORT=3306`, `DB_DATABASE=ayurbot`, `DB_USERNAME=root`, and a blank
`DB_PASSWORD`. The example uses file cache and synchronous queues so local API
throttling works without a Redis server.

The local-only seeder adds two clearly labeled demo medicine listings and a
demo Vaidya with pending, absent credentials. In `local` or `testing`, the
directory exposes that profile with `is_demo: true` and
`credential_verified: false`; appointment requests reject it. The seeder is
idempotent and refuses to run in other environments. Demo profiles are never
returned by production directory or catalog queries.

Pilot migrations add practitioner-credential and consultation-request data,
Vaidya consultation languages, and the `is_demo` seller flag. Existing finance
controllers and routes are retained. Do not run `migrate:fresh` on a database
with data.

## Public contract (`/api/v1`)

- `GET /catalog/medicines?query=&region=&page=` — only in-stock medicines whose medicine, recorded seller approval, and seller approval are all `approved`. Returns paginated Laravel data with `brand` mapped from `brand_name` and the seller's id/name/region.
- `GET /catalog/vaidhyas?region=&language=&page=` — only approved Vaidya sellers with a credential in `approved` status and non-null review timestamp and reviewer. The returned `credential_status` is always `approved`; pending, rejected, and incomplete review records are excluded.
- `POST /consultation-requests` — accepts only `vaidhya_id`, `full_name`, `phone`, `preferred_language`, `preferred_time`, and `consent: true`. Creates a pending request and returns its id/status. No symptom or medical-history fields are accepted or stored. Requests are throttled; validation failures return 422.

Public catalog reads are limited to 60 requests/minute per client; appointment intake is limited to 10/minute. Catalog page size is 20.

## Credential review operations

There is no client-controlled verified flag. Both operations require `Authorization: Bearer <Sanctum-token>` for a user whose role is `admin` or `super_admin` (not `finance_admin`):

1. `PUT /api/v1/admin/vaidhyas/{seller}/credential` records the credential type and private registry/reference string. It always resets the status to `pending`; the reference is encrypted at rest and excluded from API responses and audit records.
2. A different admin must call `PATCH /api/v1/admin/vaidhyas/{seller}/credential/review` with `{"status":"approved"}` or `{"status":"rejected","reviewer_note":"..."}`. The operation stores the reviewer id/timestamp and an audit entry. A submitter cannot approve their own submission.

Only then can an approved Vaidya appear publicly; the seller itself must separately have seller `approval_status=approved`. Apply least privilege to admin accounts and protect the credential reference/document source using the organization's normal evidence-handling process.

## Scope

This is a pilot intake/catalog API, not a medical advice service. It does not diagnose or collect symptoms/history. Payment and live payment credentials are out of scope; any payment work must remain sandbox-only.
