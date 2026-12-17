# Faz 3 Testi — Admin Backend API

## Verified endpoints

- `/api/admin/dashboard`
- `/api/admin/companies`
- `/api/admin/users`
- `/api/admin/restaurants` + `/approvals`
- `/api/admin/pdf-approvals`
- `/api/admin/slug-change-requests`
- `/api/admin/audit-logs`
- company/restaurants/menus assignment and scoped APIs used by the frontend.

## Contract

- Platform lists use pagination and capped `size <= 100`.
- Sort property is allowlisted.
- `ADMIN`/`SUPER_ADMIN` can review; sensitive create/deactivate/member-role writes are `SUPER_ADMIN`.
- PDF preview is streamed server-side; response does not expose a physical path.
- `PUT` and `PATCH` update restaurant assignments; `DELETE` deactivates.
- Critical successful mutations create DB audit records with redacted detail.

## Commands

```bash
bash scripts/quality-gates.sh
docker compose config --quiet
```

## Result

2026-12-16: backend 168 executed tests passed; 2 Docker integration tests skipped. Compose config passed. Live HTTP endpoint smoke not executed because Docker daemon was unavailable; do not report as passed.
