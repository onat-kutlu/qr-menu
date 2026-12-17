# Admin Paneli — Faz 8: Kalite ve Kabul

## Commands

```bash
bash scripts/quality-gates.sh
cd frontend && npm run test:e2e
```

Java 21 zorunludur. `mvn clean verify`; ardından `npm ci`, 34 frontend Vitest, lint/type check ve Vite build çalışır.

## Current result — 2026-12-16

- Backend: 170 tests; 168 passed, 2 Docker/Testcontainers skipped.
- Frontend: 14 files / 34 tests passed.
- TypeScript/lint/build: passed.
- Compose config/shell syntax: passed.
- Docker/Playwright: **SKIPPED (not passed)** because daemon unavailable.

## Actual acceptance

- [x] Auth/role/tenant matrix.
- [x] Company, assignment, restaurant, PDF, slug, analytics, rate, storage, audit tests.
- [x] Frontend component/workflow tests.
- [x] Java 21 and non-Docker quality gate.
- [ ] Compose/browser E2E.
- [ ] VPS smoke.
- [ ] Production TLS deployment.

`preprod`/`prod` için temporary IP/HTTP kabul edilemez. DNS/TLS
cert/key/expiry/domain, preflight, HSTS/HTTPS redirect ve gerçek smoke
zorunludur. TLS public `nginx-tls.conf` katmanında sonlandırılır; internal
backend upstream HTTP'dir ve `application-prod.yml` bunu yansıtır.
