# Public Landing Faz 4 Testi

## Executed

- Backend: 170 reports, 0 failures/errors, 2 Docker-skipped.
- Frontend: 14 files / 34 tests passed.
- Type/lint/build: passed.
- Compose config/shell syntax: passed.

## Not executed

`npm run test:e2e` returned **SKIPPED (not passed)** because Docker daemon unavailable. Therefore no claim for:

- Container runtime/health.
- Real browser mobile layout.
- QR→landing→PDF end to end.
- Nginx concurrency/bandwidth.
- VPS/production TLS smoke.

See [../../quality-gates.md](../../quality-gates.md).
