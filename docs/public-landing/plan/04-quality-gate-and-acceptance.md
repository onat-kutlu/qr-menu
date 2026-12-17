# Public Landing — Faz 4: Kalite ve Kabul

## Automated non-Docker acceptance

```bash
bash scripts/quality-gates.sh
```

Passed on 2026-12-16:

- Backend 170 reported: 0 failures/errors, 2 Docker-skipped, 168 executed.
- Frontend 14 files / 34 tests.
- Type/lint and production build.

This includes public service/controller/component, storage, analytics and authorization tests.

## Browser/Compose acceptance

```bash
cd frontend
npm run test:e2e
```

Current result: **SKIPPED (not passed)** — daemon unavailable. The seven authored Playwright scenarios include public mobile, QR/PDF, canonical aliases, dedupe/approval/publish and session behavior; none is claimed executed in this evidence window.

## Production gate

Temporary IP/HTTP supports only explicit MVP testing. Preprod/prod require DNS, valid TLS cert/key, HTTPS redirect/HSTS and deployment smoke.
