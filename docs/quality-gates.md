# Quality gates

**Verified 2026-12-16.** This is the current acceptance record, not a claim that
Docker/Browser tests ran.

## Automated non-Docker gate

Run the combined backend and frontend validation from the repository root:

```bash
bash scripts/quality-gates.sh
```

Maven enforces JDK 21, selects a Java 21 toolchain, compiles with `--release 21`, runs unit/static/MockMvc tests, and runs PostgreSQL Testcontainers tests where Docker is available. Java 26 is intentionally rejected. The frontend gate installs from the lockfile, runs Vitest, TypeScript lint/type checking, and creates the production bundle.

Current result: passed. Surefire reported **170 tests**, with **0 failures and 0
errors**; **2 Docker/Testcontainers tests were skipped**, so 168 backend tests
executed. Vitest reported **14 files / 34 tests passed**. TypeScript/lint and
production build passed.

## Browser and Compose gate

Run:

```bash
cd frontend
npm run test:e2e
```

When Docker is unavailable, the runner prints an explicit **SKIPPED (not passed)** result. The 2026-12-16 run produced exactly that result because the Docker daemon socket was unavailable. This is not a passed Compose or browser acceptance.

With Docker, the runner creates an isolated `qr-menu-e2e` stack and disposable named volumes, seeds local-only identities, installs Chromium, and exercises the four-role UI matrix, approval/publication workflow, QR/PDF behavior, logout replay, stale aliases/previews, approval pagination, and mobile public layouts. Seven authored Playwright scenarios exist (including a four-role parameterized test). Existing `.env` and production-like data are not consumed. `E2E_BASE_URL` can target an already-running disposable environment; otherwise the generated stack is removed automatically. Set `E2E_KEEP_STACK=1` only when debugging.

Static infrastructure validation also passed on 2026-12-16:

```bash
docker compose config --quiet
bash -n scripts/backup-db.sh scripts/restore-db.sh scripts/preflight.sh \
  scripts/run-e2e.sh scripts/quality-gates.sh
```

## Manual VPS smoke

The manual helper performs health, frontend, anonymous-protection, optional public-menu, and optional authenticated logout-replay checks without writing to the VPS:

```bash
SMOKE_BASE_URL=https://qr.example.test \
SMOKE_PUBLIC_SLUG=known-active-slug \
bash scripts/vps-quality-smoke.sh
```

To exercise an already-authorized administrator, add `SMOKE_ADMIN_EMAIL` and `SMOKE_ADMIN_PASSWORD` from a secure shell environment. Do not place those values in repository files or command history. Database contents and `.env` files are never modified by this helper.

The VPS helper has not been executed in the current evidence window. A deployment
is not accepted merely because local tests or `docker compose config` pass.
