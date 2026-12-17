# Faz 7 Testi — Docker, Nginx, Local Runtime

## Executed static checks

```bash
docker compose config --quiet
bash -n scripts/backup-db.sh scripts/restore-db.sh scripts/preflight.sh \
  scripts/run-e2e.sh scripts/quality-gates.sh
```

Both passed. Compose includes backend/frontend/Postgres/Redis/Nginx and healthchecks. Menus/logos/logs/backups are persisted under host `storage/`; DB/Redis host ports are loopback.

## Runtime command

```bash
cp .env.example .env
docker compose up -d --build
docker compose ps
curl http://localhost:8081/health
curl http://localhost:8081/api/health
```

## 2026-12-16 result

Docker daemon socket was unavailable. Therefore:

- [ ] Stack build/start/health
- [ ] Nginx HTTP/browser routing
- [ ] Logo persistence after recreation
- [ ] Compose Playwright E2E

These are **SKIPPED (not passed)**, not failed and not accepted. Re-run after Docker starts.

Temporary IP/HTTP is an MVP-only test exception. `preprod`/`prod` require TLS/DNS/cert preflight.
