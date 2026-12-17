# Admin Paneli — Manuel Test Rehberi

## Ön koşul

Bu dosya elle çalıştırılacak senaryodur; 2026-12-16 oturumunda Docker daemon yoktu, aşağıdaki kutular kanıt gereği **işaretlenmemiştir**.

```bash
cp .env.example .env
docker compose config --quiet
docker compose up -d --build
curl http://localhost:8081/health
```

Yerel seed kimlikleri gerekiyorsa yalnız `scripts/seed-local-users.*` akışını disposable/local ortamda kullanın. `.env`'deki `ADMIN_EMAIL/PASSWORD` tek başına kullanıcı seed etmez.

## Rol akışları

### SUPER_ADMIN

- [ ] Login ve platform dashboard.
- [ ] Company create/status/deactivate.
- [ ] Company user create, membership rol değişikliği, user deactivate.
- [ ] Restaurant/PDF/slug approval ve audit.
- [ ] Company status/quota mutation.

### ADMIN

- [ ] Platform listeleri/analytics/audit erişimi.
- [ ] Restaurant/PDF approve-reject-preview ve slug approve.
- [ ] Restaurant status/quota update.
- [ ] Super Admin-only create/deactivate/role kontrollerinde 403 veya gizli control.

### COMPANY_ADMIN

- [ ] Company seçimi ve restoran listesi.
- [ ] Restoran create → PENDING.
- [ ] Company user create + restaurant assignment/permission.
- [ ] Multipart PDF upload → PENDING.
- [ ] Approved PDF publish → LIVE; eski aynı dil ARCHIVED.
- [ ] QR görünüm; logo multipart API testi.

### COMPANY_USER

- [ ] Yalnız assignment yapılan restoranları görür.
- [ ] `UPLOAD_MENU` varsa menu upload; yoksa 403.
- [ ] `VIEW_QR_CODE`/`VIEW_MENU` izinleri doğrulanır.
- [ ] Platform approval/create endpointleri 403.

## Public

- [ ] `/qr/menu/{slug}` metadata.
- [ ] Sadece active restaurant + LIVE dilleri.
- [ ] PDF inline/no-store ve opaque path.
- [ ] Eski slug: 301 metadata/logo, 308 open/pdf canonical redirect.
- [ ] Logo persistence after container recreation.
- [ ] Analytics `visitId` dedupe ve event semantics.

## Oturum/audit/rate

- [ ] Logout sonrası aynı JWT protected isteği 401.
- [ ] Password reset/change sonrası tüm eski JWT'ler 401.
- [ ] Login/public/PDF rate limit; Redis outage 503.
- [ ] Kritik transition audit kaydı; secrets redacted.

## TLS/cleanup

Geçici MVP `temporary-ip-http` yalnız IP smoke için işaretlenebilir. Production için bu manuel pass geçersizdir; TLS preflight, real DNS/cert, HTTPS redirect/HSTS ve VPS smoke gerekir.

```bash
docker compose logs --tail=200 backend frontend nginx
docker compose down
# Disposable E2E named volumes only: docker compose down -v --remove-orphans
```
