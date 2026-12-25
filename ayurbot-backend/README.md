# Ayurbot Backend (`ayurbot-backend`)

Standalone backend & web portal starter for **Ayurbot** (`ayurbot.in`), ready to be moved into its own Git repository.

> **Why `seller/` instead of `vendor/`?**  
> PHP/Composer reserves `api/vendor/` exclusively for installed third-party dependencies (and ignores it in `.gitignore`). All business modules, routes, API controllers, and React web portal directories use **`seller/`** so nothing collides with Composer.

## Directory Layout

```text
ayurbot-backend/
├── .gitignore                  # Ignores api/vendor/ (Composer deps), node_modules/, .env
├── infra/
│   └── docker-compose.yml      # MySQL 8, Redis, Mailpit (local Email OTP inbox)
├── api/                        # Laravel 11+ REST API (/api/v1)
│   ├── composer.json
│   ├── .env.example
│   ├── routes/api.php          # Public, Auth/OTP, Customer, Seller (/seller/*), Admin (/admin/*)
│   ├── database/
│   │   ├── migrations/         # Core schema + double-entry seller_ledger_entries & payouts
│   │   └── seeders/            # AyurbotSampleSeeder (users, sellers, medicines, balances)
│   └── app/
│       ├── Models/
│       ├── Services/           # SellerLedgerService (paise integer accounting)
│       └── Http/Controllers/Api/V1/
│           ├── Seller/         # Seller portal endpoints (strictly scoped to own seller_id)
│           └── Admin/          # Admin & Finance Console endpoints (web-only)
└── web/                        # React + TypeScript + Vite SPA
    └── src/
        ├── theme.css           # Obsidian & Champagne Luxe shared tokens
        └── features/
            ├── seller/         # /seller/* Seller Web Portal
            └── admin/          # /admin/* Admin Web Dashboard & Finance Reports
```

## Quick Start (after extracting to its own repo)

1. Start local infrastructure:
   ```bash
   docker compose -f infra/docker-compose.yml up -d
   ```
2. Install & seed Laravel API:
   ```bash
   cd api
   composer install
   cp .env.example .env
   php artisan key:generate
   php artisan migrate --seed
   php artisan serve
   ```
3. Run React Seller & Admin portals:
   ```bash
   cd web
   npm install
   npm run dev
   ```
   - Seller Web Portal: `http://localhost:5173/seller`
   - Admin Web Dashboard: `http://localhost:5173/admin`
   - Local Email OTP Inbox (Mailpit): `http://localhost:8025`

See `../BACKEND_ARCHITECTURE.md`, `../AUTH_AND_OTP_SPEC.md`, and `../PRODUCTION_ROADMAP.md` for full specifications, NFR targets, and security rules.
