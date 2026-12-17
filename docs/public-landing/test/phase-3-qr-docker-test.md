# Public Landing Faz 3 Testi

## Static

- [x] Compose config valid.
- [x] Nginx `/api`, `/qr`, `/`, PDF and health routing.
- [x] QR content `/qr/menu/{slug}`; PNG and SVG.
- [x] Old slug retained and canonical redirect contract.
- [x] Logo storage mounted persistently.

## Runtime

```bash
docker compose up -d --build
curl http://localhost:8081/health
curl http://localhost:8081/api/health
```

On 2026-12-16 Docker daemon was unavailable. Stack, QR scan in a browser, PDF streaming, Nginx limits and persistence are **SKIPPED (not passed)**.
