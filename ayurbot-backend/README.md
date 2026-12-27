# Ayurbot Backend Pilot

The current backend is a Laravel 12 API in `api/`. This directory is still
nested in the Ayurbot project; moving it into a standalone repository remains
future work.

The pilot supports Sanctum portal authentication (`/api/v1/auth/login`, `/logout`,
`/me`), public medicine and reviewed-Vaidya catalogs, credential review (dual
control), appointment requests, DMRA 1954-screened seller clinic & medicine
management, seller/admin finance & ledger endpoints, admin moderation queues,
audit logs, and the live React Seller (`/seller/*`) & Admin (`/admin/*`) web
portals in `web/`. Customer Email OTP, checkout, payment gateway webhooks, and
reviews/media remain future work.

## Local XAMPP Quick Start

Create a MySQL database named `ayurbot`, then from PowerShell:

```powershell
cd E:\development\ayurbot\ayurbot-backend\api
Copy-Item .env.example .env
```

Set `.env` to `DB_HOST=127.0.0.1`, `DB_PORT=3306`,
`DB_DATABASE=ayurbot`, `DB_USERNAME=root`, and a blank `DB_PASSWORD`. The
example uses file cache and synchronous queues for local use. Then run:

```powershell
php artisan key:generate
php artisan migrate
php artisan db:seed
php artisan test
php artisan serve --host=0.0.0.0 --port=8000
```

The local-only seeder adds clearly labeled demo medicines and a Vaidya profile
that is explicitly unverified and cannot receive appointment requests. It
refuses to run outside local/testing, and demo records are hidden in
production.

For the full API setup and contract, see [`api/README.md`](./api/README.md).
Project goals, architecture, roadmap, and auth specifications are in
[`../docs/`](../docs/).
