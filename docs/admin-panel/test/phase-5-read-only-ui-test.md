# Faz 5 Testi — Read-only UI

## Verified UI/API bindings

- Dashboard → `/api/admin/dashboard`.
- Companies/users/restaurants/approvals/audit → corresponding `/api/admin/*` list.
- Company workspace → `/api/companies`, scoped users/restaurants/menus/assignments.
- Analytics → same dashboard summary; daily landing/menu counts and top restaurants.
- Public landing → public metadata endpoint.

Tables use shared pagination/error/loading/empty handling. Search and filters are carried in query parameters. Physical file paths are not presented.

## Current evidence

Frontend component tests and production build passed in the 34-test suite. Existing screens are no longer read-only in all cases; mutation forms implemented in Phase 6 are part of the current product.

## Open runtime check

Browser rendering against Nginx/backend and responsive manual navigation remain **not executed** because Docker daemon was unavailable.
