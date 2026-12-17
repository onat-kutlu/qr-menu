# Faz 6 Testi — Workflow ve Formlar

## Verified by automated tests

- Company create/status/deactivate and user create/role/deactivate authority.
- Company user creation and restaurant assignment permission updates.
- Restaurant create/approval/reject, status/quota update.
- Menu multipart upload, approve/reject/refund, publish/archive.
- Slug request reservation, approve, historical canonical redirect.
- QR generation and audit transition records.
- Upload/response does not expose physical PDF/logo path.

## Manual browser scenarios

1. Super Admin creates company/user and changes membership role.
2. Company Admin creates pending restaurant, platform admin approves.
3. Company Admin assigns Company User permissions.
4. Permitted Company User multipart-uploads menu.
5. Platform Admin previews/approves/rejects menu.
6. Platform or Company Admin publishes approved menu and verifies one live/language.
7. Change slug; old public alias receives permanent redirect.
8. Verify audit page and logout replay.

## Result

Automated service/component tests passed. Browser scenarios and logo upload UI are not claimed:

- Playwright: **SKIPPED (not passed)**, Docker unavailable.
- Logo upload backend exists; current React UI has no logo upload form.
