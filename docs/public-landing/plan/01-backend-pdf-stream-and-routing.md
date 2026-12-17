# Public Landing — Faz 1: Backend PDF Stream ve Routing

## Routes

```text
GET /api/public/menus/{slug}
GET /api/public/menus/{slug}/open?lang=
GET /api/public/menus/{slug}/pdf?lang=
GET /api/public/menus/{slug}/logo
```

All resolve the global slug registry. Historical aliases permanently redirect. Public service requires active company, active restaurant, and live menu file for PDF.

## Security

- Server resolves opaque relative storage paths; API never returns physical paths.
- PDF stream is inline/no-store and logo is content typed/no-cache.
- Unknown/inactive/missing menu yields not found, not a storage detail.
- Backend Redis limiting: public 60/60s, PDF 10/60s. Nginx adds auth/public/PDF request, connection and bandwidth limits.

## Analytics

Metadata records `LANDING_VIEW`; `/open` and `/pdf` record `MENU_OPEN`. Same visit/dimension/day is deduplicated. Calling `/open` and then `/pdf` with the same visit can dedupe because the dimension is the same event/language.

## Acceptance

Controller/service/storage/analytics tests pass. Real Nginx/PDF transfer remains **not executed** because Docker daemon was unavailable.
