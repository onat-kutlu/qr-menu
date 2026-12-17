# Faz 1 Testi — Güvenlik ve Tenant İzolasyonu

## Automated evidence

`ApiAuthorizationRoleMatrixTest` verifies 48 role/endpoint cases. Auth/JWT/Redis revocation, recovery, company access, restaurant permission and rate-limit suites passed in the 2026-12-16 Java 21 gate.

Verified:

- Anonymous protected route → 401; wrong platform/company authority → 403.
- `COMPANY_ADMIN`/`COMPANY_USER` membership cannot grant `ADMIN`/`SUPER_ADMIN`.
- Platform role is read from `users.global_role`, not JWT role claims.
- Company Admin sees full company restaurant scope; Company User requires `RestaurantUser` permission.
- Logout revokes/blacklists the JWT; reset/change password revokes all user JWTs.
- Rate-limit Redis outage returns 503.

## Manual matrix

- `ADMIN`: platform read/approval; not Super Admin-only create/deactivate/member-role.
- `SUPER_ADMIN`: all admin operations plus sensitive platform writes.
- `COMPANY_ADMIN`: only membership company; can create/assign/upload/publish.
- `COMPANY_USER`: only active restaurant assignment permissions.

Manual browser role pass is **not executed**; Playwright was **SKIPPED (not passed)** because Docker was unavailable.

## Result

- [x] Automated role matrix and security suites.
- [ ] Browser/E2E role smoke.
