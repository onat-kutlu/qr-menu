# Faz 0 Testi — Kararlar ve Mevcut Durum

## Executed static checks

- Route/role/storage behavior was reconciled against Java, React, Flyway and Docker files.
- Frontend is React/Vite; API is same-origin `/api`.
- Platform authority is `users.global_role`; company membership authority is `company_users.role`.
- Public route is `/qr/menu/{slug}` and backend prefix is `/api`.

## Evidence

```bash
bash scripts/quality-gates.sh
docker compose config --quiet
```

2026-12-16: non-Docker gate passed. Backend reported 170 tests (168 executed, 2 Docker-skipped, 0 failure/error); frontend 34/34; build/type/lint passed.

## Result

- [x] Architecture decision record
- [x] Role separation
- [x] Route contract
- [x] Docker topology/static config
- [ ] Docker daemon-dependent acceptance: **not executed**
