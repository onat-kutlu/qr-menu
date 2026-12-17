# Faz 2 Testi — Veri Modeli, Approval ve Storage

## Automated

Current Java suite covers:

- Flyway static/mapping/integrity migrations V001–V014.
- Restaurant approval state transitions.
- PDF pending→approved/rejected and approved→live/archive.
- Same-period quota refund; UTC month rollover.
- SHA-256 duplicate detection; version and one-live constraints.
- PDF size/page/corruption/encryption validation.
- Multipart-only controllers, opaque upload responses and storage path validation.
- Logo image type/signature/size validation and owned path cleanup.

## Manual when Docker is available

1. Start isolated stack.
2. Multipart PDF upload and verify pending status/usage increment.
3. Reject it; verify same-period usage refund.
4. Upload logo by multipart; restart/recreate backend and verify `/api/public/menus/{slug}/logo`.
5. Verify API responses never contain physical paths.

## Result

- [x] Unit/static/service evidence.
- [ ] Two PostgreSQL Testcontainers tests and runtime upload/logo persistence; skipped due unavailable Docker daemon.
- [ ] External object storage: future scope, not an MVP failure.
