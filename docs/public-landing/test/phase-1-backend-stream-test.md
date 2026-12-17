# Public Landing Faz 1 Testi

## Automated

Passed:

- Active restaurant/company and LIVE menu gating.
- PDF and logo path ownership; no physical path in response.
- Inline PDF/no-store headers; logo content type.
- 301/308 canonical redirect with query retention.
- Landing/menu-open analytics and same-day `visitId` dedupe.
- PDF/public rate limit behavior.

## Manual

With Docker:

```bash
curl -i "http://localhost:8081/api/public/menus/SLUG"
curl -i "http://localhost:8081/api/public/menus/SLUG/pdf?lang=tr&visitId=test"
```

2026-12-16 runtime transfer was **not executed**; Docker daemon unavailable.
