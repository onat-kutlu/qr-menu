# Public Landing — Faz 0: Sözleşme ve Kararlar

## Public contract

- Page: `GET /qr/menu/{slug}`.
- Metadata: `GET /api/public/menus/{slug}?visitId=...`.
- Open metadata: `GET /api/public/menus/{slug}/open?lang=xx&visitId=...`.
- PDF stream: `GET /api/public/menus/{slug}/pdf?lang=xx&visitId=...`.
- Logo: `GET /api/public/menus/{slug}/logo`.

`ACTIVE` restaurant + active company + existing `LIVE` menu file is required. Metadata exposes only business fields and opaque URLs. There is no physical `filePath`.

## Slug

`restaurant_slugs` is authoritative. Historical slug is retained permanently and redirects to canonical: metadata/logo 301, open/pdf 308. Query string is preserved.

## PDF

Frontend language links use direct `/pdf`; `/open` remains a compatible JSON metadata endpoint. PDF is inline, `application/pdf`, `Content-Disposition: inline`, `Cache-Control: private, no-store`.

## Analytics

Browser `visitId` in localStorage deduplicates same event/restaurant/language/calendar-day. Missing `visitId` does not deduplicate. IP is stored only as SHA-256 hash.

## Status

- [x] Contract implemented and covered by controller/service/component tests.
- [ ] Browser/Compose run not executed; Docker unavailable on 2026-12-16.
