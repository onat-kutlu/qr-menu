# Admin Paneli — Güvenlik ve Deploy Review

## Verified controls

- Platform role is only `users.global_role`; membership roles are constrained to `COMPANY_ADMIN`/`COMPANY_USER`.
- JWT auth is stateless but Redis active-token membership is mandatory; token blacklist is checked.
- Logout revokes; password change/reset revokes all active sessions.
- 401/403 JSON, company scope, restaurant permission and 48-case role matrix tests.
- Multipart upload only. PDF/logo paths are owned/opaque; symlink/path traversal checks exist.
- Audit stores transitions and failures and redacts sensitive keys.
- Backend and Nginx rate limiting are both active, with Nginx PDF concurrency/bandwidth controls.
- Preprod/prod preflight blocks plaintext, weak secrets, invalid DNS, certificate expiry/domain mismatch/key mismatch.

## Limits/open contradictions

- `.env` rate variables are not wired to Java limit constants today.
- Temporary IP/HTTP is explicitly allowed only for `mvp`; it is not production acceptance.
- Production TLS terminates at public Nginx. The Docker-internal backend is
  intentionally HTTP, and `application-prod.yml` keeps backend server SSL
  disabled; `nginx-tls.conf` owns HTTPS/HSTS/redirect.
- Actuator health is public in MVP; production exposure/details still needs an explicit review.
- E2E/VPS/TLS runtime was not executed on 2026-12-16; Docker daemon was unavailable.

## Required commands

```bash
bash scripts/quality-gates.sh
docker compose config --quiet
SPRING_PROFILE=mvp scripts/preflight.sh
```

For preprod/prod replace profile and provide valid real TLS configuration. Never place secrets/tokens/private keys in docs, logs or commits.

## Decision

Current code passed non-Docker quality/security tests. Production deployment remains blocked until the open contradictions and runtime TLS gates are resolved and evidenced.
