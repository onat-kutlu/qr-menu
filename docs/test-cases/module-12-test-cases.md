# Modül 12 — Logging, Backup ve Deploy

## Executed

- `scripts/quality-gates.sh`: passed; Java 21, backend, frontend, build.
- `docker compose config --quiet`: passed.
- Shell syntax for backup/restore/preflight/E2E/quality scripts: passed.
- Audit transition/redaction and storage ownership tests: passed.

## Operational contract

```bash
bash scripts/backup-db.sh
bash scripts/restore-db.sh <path-to.sql.gz>
SPRING_PROFILE=mvp scripts/preflight.sh
```

Logs/menus/logos/backups persist under `storage/` bind mounts. Logo storage is host-mounted. Deploy workflow contains backup, preflight, health/smoke and rollback; DB rollback is not automatic.

## Not executed

Docker stack, E2E, VPS deploy/rollback and real TLS smoke were **SKIPPED/not executed** because Docker daemon was unavailable. Temporary IP/HTTP does not satisfy production TLS. See [../backup-and-deploy.md](../backup-and-deploy.md).
