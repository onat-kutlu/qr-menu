# Modül 3 — Restoran, Assignment ve Slug

- Company Admin restoran oluşturur: `PENDING_APPROVAL`.
- Platform Admin/Super Admin approve `ACTIVE`, reject `INACTIVE`.
- Slug registry `CURRENT/HISTORICAL/RESERVED`; normalized global uniqueness.
- Company Admin slug değişikliği ister; platform onaylar.
- Historical public slug permanent redirect: info/logo 301, open/PDF 308.
- QR path `/qr/menu/{slug}`; new menu publication does not change QR.
- Restaurant create/approval/slug/redirect/permissions tests passed.
- Container/browser QR smoke **not executed** (Docker unavailable).
