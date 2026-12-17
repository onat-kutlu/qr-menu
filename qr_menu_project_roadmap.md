# QR Menü — Doğrulanmış MVP Durumu ve Sonraki Adımlar

> Bu dosya ürün hedefini korur ancak mevcut davranış için `src/`, `frontend/src/`, migration'lar ve test çıktısı otoritedir. Plan aşamaları geriye dönük uygulama kaydıdır; eski “yapılacak” maddeleri tamamlanmış gibi yorumlanmamalıdır.

## 1. Ürün

Şirket → şirket üyeliği → restoran → platform onayı → PDF yükleme → platform PDF onayı → yetkili yayımlama → QR landing → canlı PDF ve analytics.

İmplementasyon sıra olarak PDF upload'u `PENDING_APPROVAL` restoranda da izinlere göre
kabul eder; public görünürlük yine restoran `ACTIVE` olmadan açılmaz. Onay, upload
ve publish teknik yetkileri ayrı kontrollerle uygulanır.

- Bir şirket birden fazla restoran sahibi olabilir.
- Platform rolleri `users.global_role` içinde `SUPER_ADMIN`/`ADMIN` olur.
- Şirket rolleri `company_users.role` içinde yalnız `COMPANY_ADMIN`/`COMPANY_USER` olur.
- `COMPANY_USER` restoran erişimini `restaurant_users.permissions` ile sınırlı alır.
- Müşteri girişi yoktur; `/qr/menu/{slug}` publictir.
- Bir restoran/dilde aynı anda en fazla bir `LIVE` menü vardır.
- Fiziksel PDF/logo yolları API'ye çıkmaz.

## 2. Doğrulanmış mimari

| Katman | Mevcut seçim |
|---|---|
| Backend | Java 21 + Spring Boot 3.3.2 |
| Build | Maven, Java enforcer/toolchain, `--release 21` |
| Data | PostgreSQL 16, Flyway V001–V014 |
| Oturum/rate-limit | Redis 7 |
| Storage | Konteyner altında `/app/storage`, host bind `./storage` |
| Frontend | React 18 + Vite + TypeScript |
| Edge | Nginx, same-origin `/api`, SPA route fallback |
| Package | Docker Compose; ayrı backend, frontend, Postgres, Redis, Nginx |

## 3. Rol/özellik matrisi

| Yetki | ADMIN | SUPER_ADMIN | COMPANY_ADMIN | COMPANY_USER |
|---|---:|---:|---:|---:|
| Platform dashboard/list/audit/analytics | ✓ | ✓ | — | — |
| Şirket oluştur/deactivate | — | ✓ | — | — |
| Şirket status | ✓ | ✓ | — | — |
| Platform user create/role/deactivate | — | ✓ | — | — |
| Restoran approval | ✓ | ✓ | — | — |
| PDF preview/approval/rejection | ✓ | ✓ | — | — |
| Slug-change approval | ✓ | ✓ | — | — |
| Restoran status/quota | ✓ | ✓ | — | — |
| Şirket/restoran oluşturma | — | —* | ✓ | — |
| Şirket kullanıcısı oluşturma | — | ✓ | ✓ | — |
| Restaurant assignment/izin yönetimi | ✓ | ✓ | ✓ | — |
| PDF publish | ✓ | ✓ | ✓ | — |
| PDF upload | Platform validator erişimi | Platform validator erişimi | ✓ | `UPLOAD_MENU` |
| Restoran/menü/QR okuma | ✓ | ✓ | ✓ | İzinli assignment |

\* Platform global rolü şirket üyeliği yaratmaz. Şirket scoped endpoint'ler kendi üyelik/validator kuralını uygular.

Assignment izinleri: `VIEW_RESTAURANT`, `VIEW_MENU`, `UPLOAD_MENU`, `VIEW_QR_CODE`. Assignment yalnızca aktif `COMPANY_USER` içindir; şirketten çıkarma ve `COMPANY_ADMIN` rolüne yükseltme assignment'ları pasife alır.

## 4. API yolu

### Public/auth/health

```text
GET  /qr/menu/{slug}                                  frontend route
GET  /api/public/menus/{slug}
GET  /api/public/menus/{slug}/open?lang=tr
GET  /api/public/menus/{slug}/pdf?lang=tr
GET  /api/public/menus/{slug}/logo
POST /api/auth/login
POST /api/auth/logout
POST /api/auth/register
POST /api/auth/refresh
POST /api/auth/forgot-password
POST /api/auth/reset-password
POST /api/auth/change-password
POST /api/auth/verify-email
POST /api/auth/request-verification-code
GET  /api/health | /api/info | /actuator/health
```

### Company/restaurant/menu

```text
POST /api/restaurants
GET  /api/restaurants/company/{companyId}
GET  /api/restaurants/{restaurantId}
POST /api/restaurants/{restaurantId}/slug-change
POST /api/restaurants/{restaurantId}/logo/upload
GET  /api/restaurants/{restaurantId}/qr?format=png|svg

POST /api/menus/upload
GET  /api/menus/restaurant/{restaurantId}
POST /api/menus/{menuVersionId}/approve
POST /api/menus/{menuVersionId}/publish
POST /api/menus/{menuVersionId}/reject

GET /api/companies
GET /api/companies/{companyId}
GET /api/companies/{companyId}/users
POST /api/companies/{companyId}/users
POST /api/companies/{companyId}/users/{userId}?role=...
DELETE /api/companies/{companyId}/users/{userId}

GET/POST /api/companies/{companyId}/restaurant-users
GET      /api/companies/{companyId}/restaurant-users/permissions
PUT/PATCH /api/companies/{companyId}/restaurant-users/{assignmentId}
PATCH /api/companies/{companyId}/restaurant-users/{assignmentId}/deactivate
DELETE /api/companies/{companyId}/restaurant-users/{assignmentId}
```

`PUT`/`PATCH` assignment güncellemesinin ikisi de permission listesini değiştirir. `DELETE` assignment için deactivate semantiğidir. `/api/companies` üzerinden şirket oluşturma ve `/api/admin/companies` üzerinden oluşturma yalnız `SUPER_ADMIN` içindir.

### Admin

```text
GET  /api/admin/dashboard
GET  /api/admin/companies
POST /api/admin/companies
GET  /api/admin/companies/{id}
PATCH /api/admin/companies/{id}/status
DELETE /api/admin/companies/{id}

GET/POST /api/admin/users
GET /api/admin/users/{id}
PATCH /api/admin/users/{id}/deactivate
PATCH /api/admin/users/{id}/role
GET /api/admin/restaurants
GET /api/admin/restaurants/{id}
PATCH /api/admin/restaurants/{id}
GET /api/admin/restaurants/approvals
POST /api/admin/restaurants/approvals/{id}/approve
POST /api/admin/restaurants/approvals/{id}/reject
GET /api/admin/pdf-approvals
POST /api/admin/pdf-approvals/{id}/approve
POST /api/admin/pdf-approvals/{id}/reject
GET /api/admin/pdf-approvals/{id}/preview
GET /api/admin/slug-change-requests
POST /api/admin/slug-change-requests/{id}/approve
GET /api/admin/audit-logs
```

Listeler `items`, `page`, `size`, `totalElements`, `totalPages`, `first`, `last`; `size` en fazla 100.

## 5. Durum makineleri

### Restoran

```text
PENDING_APPROVAL --admin approve--> ACTIVE
PENDING_APPROVAL --admin reject--> INACTIVE
ACTIVE/PENDING olmayan admin status update'lerinde PENDING geçişleri approval API'sine zorlanır
```

### PDF

```text
PENDING_APPROVAL --platform approve--> APPROVED
PENDING_APPROVAL --platform reject--> REJECTED + aynı periyot quota kredisi
APPROVED --platform/company admin publish--> LIVE
LIVE --same restaurant/language new publish--> ARCHIVED
```

`Approve & Publish` tek atomik endpoint değildir. `Approve` ve `Publish` ayrı HTTP eylemleridir.

## 6. PDF, logo ve quota

- Upload endpointleri yalnız `multipart/form-data` kullanır:
  - Menu: `POST /api/menus/upload`, alanlar `file`, `restaurantId`, `language`.
  - Logo: `POST /api/restaurants/{id}/logo/upload`, alan `logo`.
- Spring multipart sınırı 10 MB. PDFBox PDF bütünlüğü/şifreleme/sayfa sayısını doğrular; varsayılan maksimum 30 sayfa.
- Aynı restoran için aynı SHA-256 tekrar yüklenemez. Versiyon numarası restoran + dil içinde artar.
- `menu_upload_limits` kalan/kullanım için otorite tablodur; eski `restaurants` quota kolonları migration ile kaldırıldı.
- Periyot `LocalDate.now(UTC).withDayOfMonth(1)`; ay dönümünde kullanım sıfırlanır. Kredi yalnız reddedilen upload'ın `quota_period_start` hâlâ güncelse iade edilir.
- Logo: PNG/JPEG/WEBP, 2 MB, imza/doğrulama; UUID dosya adı. Public logo URL'si opaque `/api/public/menus/{slug}/logo`.
- PDF/logo DTO response'ları `filePath` içermez. Depolama path doğrulaması restaurant/language/extension altında kalmayı ve symlink kaçışını engeller.

## 7. Slug ve public sözleşme

`restaurant_slugs` tablosu case-insensitive global registry:

- `CURRENT`: restoranın canonical slug'ı.
- `RESERVED`: bekleyen slug değişikliğinin geçici claim'i.
- `HISTORICAL`: onaylanmış eski slug.

Onaylanan slug değişikliğinde eski kayıt `HISTORICAL`, yeni kayıt `CURRENT` olur. Eski public alias `301` (metadata/logo) veya `308` (open/pdf) ile canonical path'e yönlendirilir; query string korunur. Public frontend old route'u canonical `/qr/menu/{slug}` history replacement ile düzeltir.

## 8. Analytics semantiği

- Başarılı landing metadata = `LANDING_VIEW`.
- Başarılı `open` veya `pdf` = `MENU_OPEN`.
- `visitId` trim edilerek en çok 100 karakter; localStorage tabanlı tarayıcı ziyaret tanımlayıcısı.
- Dedupe: event tipi + restoran + dil + `visitId` + yerel takvim günü.
- `visitId` yoksa dedupe yoktur; IP doğrudan saklanmaz, SHA-256 hash saklanır.
- Dashboard bugün raw landing/menu event sayıları, distinct landing ziyaretleri ve conversion count kullanır. Benzersiz ziyaret varsa açık oranı “aynı gün aynı restoranda landing sonrası menu açmış distinct visit”; aksi halde `menuOpens / landingViews`.
- Top restoranlar landing event count sırasındadır. Bu veri QR scan, tekil kişi veya tam müşteri analitiği değildir.

## 9. Oturum güvenliği, rate limit ve audit

- JWT signature/expiry geçerli olmalı, Redis `token:{jwt}` aktif anahtarı bulunmalı ve blacklist olmamalıdır.
- Logout aktif anahtarı silip aynı JWT'yi kalan sürede blacklist eder.
- Password change/reset tüm kullanıcının aktif token'larını siler; eski token replay'i 401 olur.
- Frontend state `sessionStorage` içindedir; logout server başarısız olsa bile lokal clear yapar.
- Backend Redis limitleri (60 sn): login/IP+email 5, public/IP+slug/category/language 60, PDF 10. Redis erişilemezse fail-closed 503.
- Nginx ikinci katman: API 100 req/sn, auth 5 req/dk, PDF 10 req/dk + iki bağlantı ve bandwidth sınırı.
- `.env`'deki `RATE_LIMIT_ENABLED/RATE_LIMIT_LOGIN_*` alanları mevcut Java sabitlerini değiştirmez; bunlar ileride configuration'a bağlanmalıdır.
- Audit DB kayıtları login/logout, failure ve kritik mutasyonları old/new state + metadata ile tutar. Credentials/token/reset/secret anahtarları redakte edilir.

## 10. Deploy/TLS kapısı

- MVP'nin `temporary-ip-http` modu yalnız güncel IP testi içindir; açıkça warning üretir.
- `preprod`/`prod` `DEPLOY_MODE=tls`, `https`, DNS `APP_DOMAIN`, `nginx-tls.conf`, 80/443 ve `CORS_ALLOWED_ORIGINS=https://...` zorunludur.
- `fullchain.pem`/`privkey.pem`, expiry/domain/key match preflight ile doğrulanır.
- TLS Nginx 308 HTTP→HTTPS ve HSTS sağlar.
- `JWT_SECRET_KEY` ≥64, `DB_PASSWORD`/`ADMIN_PASSWORD` ≥16 karakter; placeholder/weak values local dışında reddedilir.
- Production gate, TLS ön koşulları geçtiği ve gerçek deployment/browser smoke tekrarlandığı zaman kabul edilir. Şu kanıt setinde Docker daemon yoktu, bu yüzden bu kabul yapılmaz.

## 11. Kalite kanıtı (16 Aralık 2026)

```bash
bash scripts/quality-gates.sh
cd frontend && npm run test:e2e
docker compose config --quiet
```

- `scripts/quality-gates.sh`: geçti.
- Maven: 170 test, 0 failure/error; 2 Testcontainers testi Docker olmadığı için skipped (168 çalıştı).
- Frontend: 14 test dosyası, 34 test geçti.
- Frontend lint/type-check ve production build geçti.
- `docker compose config --quiet` ve ilgili shell syntax kontrolleri geçti.
- Playwright/Compose: **SKIPPED (not passed)**; daemon `...docker.sock: connect: no such file or directory`.

## 12. Tamamlanan MVP aşamaları

- [x] Proje, health ve Java 21 gate
- [x] JWT/Redis auth ve platform/membership rol ayrımı
- [x] Şirket, restoran, restaurant assignment
- [x] Slug registry ve approval/redirect
- [x] Multipart PDF/logo storage ve validation
- [x] Restoran/PDF approval, publish/archive
- [x] Public metadata/PDF/logo ve mobil React page
- [x] QR PNG/SVG
- [x] Analytics dedupe/conversion semantics
- [x] Backend + Nginx rate limiting
- [x] Platform/company admin frontend
- [x] Audit, backup/restore/deploy scriptleri
- [x] Non-Docker test/build gate
- [ ] Gerçek Docker Compose browser E2E (daemon yokken yürütülmedi)
- [ ] VPS deployment/rollback smoke acceptance (bu çalışmada yürütülmedi)

## 13. PreProd/PROD açığı

Planlanan ancak mevcut implementasyon olarak kabul edilmeyen işler:

- S3/R2/object storage adapter ve CDN; kod halen local bind-mount storage kullanır.
- Gerçek email verification/reset provider; MVP recovery policy fixed/test davranışı kullanabilir.
- Kişisel analytics tarihsel raporları; bugün yalnız günlük summary vardır.
- Production observability, alerting, harici log/metrics, otomatik backup doğrulama.
- Gerçek domain/sertifika, VPS TLS ve deployment smoke kanıtı.
- `RATE_LIMIT_*` yapılandırmasının Java'ya bağlanması veya `.env` misleading alanlarının kaldırılması.
- Production TLS'i public Nginx katmanında sonlandırılır; backend yalnızca
  Docker internal ağındaki HTTP upstream olarak çalışır. `application-prod.yml`
  server SSL'i kapatılmıştır, `nginx-tls.conf` HTTPS/HSTS/redirect sözleşmesini
  uygular.

## 14. Kabul kriteri

MVP otomatik kabulü: 168 executed backend + 34 frontend test, build/type/lint, static integrity ve compose config geçti. E2E/VPS/production kabulü ayrı kapıdır. IP/HTTP geçici test modu gerçek müşteriler veya production QR dağıtımı için TLS başarısı değildir.

İş kuralları için ayrıca [docs/business/qr-menu-business-handbook.md](docs/business/qr-menu-business-handbook.md), kalite komutları için [docs/quality-gates.md](docs/quality-gates.md) kullanın.
