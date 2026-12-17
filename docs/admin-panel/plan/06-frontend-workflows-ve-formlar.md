# Admin Paneli — Faz 6: Workflow Formları

## Implemented workflows

- `SUPER_ADMIN`: company create/deactivate; company user create; membership role; user deactivate.
- `ADMIN` ve `SUPER_ADMIN`: company status, restaurant status/quota, restaurant approve/reject, PDF preview/approve/reject, slug approve.
- `COMPANY_ADMIN`: restaurant create; company user create; restaurant assignment/izin; menu upload; approved menu publish; QR.
- `COMPANY_USER`: assignment izni kadar restaurant/menu/QR, upload; approval/publish yok.

## Form contract

- Menu upload `multipart/form-data`: `restaurantId`, `language`, `file`.
- Logo upload (backend contract; mevcut UI formu yok): multipart alan `logo`.
- Approval/publish ayrı çağrılardır; birleşik `approve & publish` yok.
- Rejection category + reason backend'e JSON olarak gider; upload quota aynı UTC periyodunda iade edilir.

## State acceptance

- Restaurant: pending → active veya inactive.
- PDF: pending → approved/rejected; approved → live; eski live → archived.
- Slug: requested/reserved → current; old → historical + permanent redirect.
- Tüm kritik mutasyonlar auditlenir; secret/path içerikleri redakte edilir.

## Evidence

Menu, restaurant, company, assignment, audit ve frontend form testleri geçti. Gerçek browser mutation E2E **not executed** because Docker daemon unavailable.

## Açık

- [ ] Compose/Playwright flow.
- [ ] Logo upload için yönetim UI'si mevcut değil; backend API var.
