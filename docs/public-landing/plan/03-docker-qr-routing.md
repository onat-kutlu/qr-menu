# Public Landing — Faz 3: Docker ve QR Routing

Nginx routes:

- `/api/` → backend, with a dedicated PDF regex location for transfer/concurrency limits.
- `/qr/` → frontend SPA; page route is `/qr/menu/{slug}`.
- `/` → frontend/admin SPA.
- `/health` → Nginx local health.

QR generation returns a PNG data URL or SVG for relative content `/qr/menu/{slug}`. QR is restaurant-slug based, so publishing another PDF for the same slug/language does not require a new QR. Approved slug change retains old alias via permanent redirect.

## Check

```bash
docker compose config --quiet
docker compose up -d --build
```

Static compose config passed. Runtime routing, PDF bandwidth/concurrency, browser landing and logo persistence were **SKIPPED (not passed)** on 2026-12-16 because the Docker daemon was unavailable.
