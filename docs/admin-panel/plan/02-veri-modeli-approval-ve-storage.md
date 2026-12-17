# Admin Paneli — Faz 2: Veri Modeli, Approval ve Storage

## Veri otoritesi

- `users.global_role`: `SUPER_ADMIN`/`ADMIN`.
- `company_users.role`: `COMPANY_ADMIN`/`COMPANY_USER`.
- `restaurant_users.permissions`: `VIEW_RESTAURANT`, `VIEW_MENU`, `UPLOAD_MENU`, `VIEW_QR_CODE`.
- `restaurant_slugs`: `CURRENT`, `HISTORICAL`, `RESERVED`; global normalized unique slug registry.
- `menu_upload_limits`: restoran kota + UTC ay kullanım otoritesi.
- `menu_versions.quota_period_start`: reddedildiğinde doğru periyot kredisini iade etmeye yarar.

## State transitions

```text
Restaurant: PENDING_APPROVAL -> ACTIVE | INACTIVE
PDF: PENDING_APPROVAL -> APPROVED -> LIVE
PDF: PENDING_APPROVAL -> REJECTED
PDF: LIVE -> ARCHIVED (same restaurant/language publish)
```

Onay ve publish farklı eylemlerdir. Restaurant `PENDING` geçişleri approval request endpointini atlayamaz.

## Upload/storage

- Menü ve logo yalnız multipart endpointleriyle yüklenir.
- Menü: PDF, ≤10 MB, varsayılan ≤30 sayfa, valid/not encrypted, SHA-256 duplicate yok.
- Logo: PNG/JPEG/WEBP, ≤2 MB; UUID dosya adı.
- Relative opaque path DB'de saklanır; `RestaurantResponse`/`MenuVersionResponse` fiziksel path sağlamaz.
- `menus/private/{restaurantId}/{lang}` ve `logos/{restaurantId}` altında path/symlink validation.
- Logo host kalıcılığı `./storage/logos:/app/storage/logos` bind mount'udur.

## Kabul

- [x] V001–V014 JPA/Flyway/static/integrity kapsamı geçti.
- [x] PDF/rejection/slug/quota/storage unit testleri geçti.
- [ ] Docker PostgreSQL integration testleri 2 skip nedeniyle execute edilmedi.
