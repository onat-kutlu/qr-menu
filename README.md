# QR Menü MVP

Çok şirketli QR menü uygulaması. Şirket yöneticileri restoran açar, şirket kullanıcılarını restoran/izin bazında görevlendirir, çok dilli PDF menü yükler ve yayımlar. Platform operatörleri restoran, PDF ve slug değişikliklerini inceler. Müşteri `/qr/menu/{slug}` üzerinden yalnızca aktif restoranın canlı menülerini görür.

## Doğrulanmış teknoloji

- Java 21 (yalnızca 21.x; Maven enforcer/toolchain ve `--release 21`)
- Spring Boot 3.3.2
- PostgreSQL 16 + Flyway
- Redis 7 (aktif JWT oturumları ve uygulama rate limiting)
- React 18, Vite 6, TypeScript 5.8
- Nginx reverse proxy; Docker Compose topolojisi
- PDFBox, ZXing

## Hızlı başlatma

Gereksinimler: Docker Compose v2 ve güçlü `.env` değerleri.

```bash
cp .env.example .env
docker compose config --quiet
docker compose up -d --build
```

Yerel geliştirme varsayılanları:

- Backend: `http://127.0.0.1:8080`
- Frontend container: `http://localhost:3000`
- Local Nginx override: `http://localhost:8081` (`.env` ile değiştirilir)
- Güncel VPS giriş noktası: `http://PUBLIC_HOST/` üzerinde port **80**; 8081 güncel deployment portu değildir.

Yerel şablon kontrolleri:

```bash
curl http://localhost:8081/health
curl http://localhost:8080/api/health
curl http://localhost:8080/actuator/health
```

Güncel canlı deploy tek kaynağı [docs/deployment-runbook.md](docs/deployment-runbook.md)'tir. Mevcut IP/HTTP MVP modu public port **80** kullanır; **8081 güncel değildir**. `preprod` ve `prod` DNS adı, HTTPS, sertifika, TLS Nginx yapılandırması ve preflight zorunludur.

## Rol modeli

Platform yetkisi yalnızca `users.global_role` alanındaki `SUPER_ADMIN` veya `ADMIN` rolünden gelir. `company_users.role` yalnızca `COMPANY_ADMIN`/`COMPANY_USER` kabul eder; şirket üyeliği hiçbir zaman platform yetkisi oluşturmaz.

| İşlem | ADMIN | SUPER_ADMIN | COMPANY_ADMIN | COMPANY_USER |
|---|---:|---:|---:|---:|
| Platform listeleri/dashboard/analytics/audit okuma | Evet | Evet | Hayır | Hayır |
| Şirket oluşturma / silme (soft deactivate) | Hayır | Evet | Hayır | Hayır |
| Şirket durumu değiştirme | Evet | Evet | Hayır | Hayır |
| Platform ekranından şirket kullanıcısı oluşturma, rol değiştirme, kullanıcı pasife alma | Hayır | Evet | Hayır | Hayır |
| Restoran onay/red, PDF preview/onay/red, slug onayı | Evet | Evet | Hayır | Hayır |
| Restoran durum/kota güncelleme | Evet | Evet | Hayır | Hayır |
| Şirket içinde restoran oluşturma | Hayır | Hayır* | Evet | Hayır |
| Şirket kullanıcısı oluşturma | Hayır | Evet | Evet | Hayır |
| Restoran assignment/izin yönetimi | Evet | Evet | Evet | Hayır |
| Menü yükleme; restoran/menü/QR görüntüleme | Evet** | Evet** | Evet | Yalnızca restoran assignment izni |
| Onaylı PDF yayımlama | Evet | Evet | Evet | Hayır |

\* Global platform rolü tek başına şirket UI/API mutasyonlarına `COMPANY_ADMIN` üyeliği sağlamaz.
\** Platform rolü servis validator'larında tüm restoranları okuyabilir/işletebilir; iş akışında operasyon kararı yine endpoint bazlıdır.

`COMPANY_USER` için `restaurant_users` atamaları `VIEW_RESTAURANT`, `VIEW_MENU`, `UPLOAD_MENU`, `VIEW_QR_CODE` izinlerinden oluşur. Atamalar yalnızca aktif şirket üyelerine yapılır; şirketten çıkarma veya `COMPANY_ADMIN` rolüne geçiş bunları pasife alır.

## Ana iş kuralları

- Restoran oluşturma `PENDING_APPROVAL` durumundadır. Platform `ADMIN` veya `SUPER_ADMIN` approve/reject eder; approve `ACTIVE`, reject `INACTIVE` sonucunu verir.
- PDF yükleme yalnız `multipart/form-data` ile kabul edilir. Gövde alanları `restaurantId`, `language`, `file`; geçerli diller `TR`, `EN`, `DE`, `FR`.
- Yüklenen PDF `PENDING_APPROVAL` olur; yalnız platform admini `APPROVED` veya `REJECTED` yapabilir. `APPROVED` tek başına müşteriye görünmez.
- Yayımlama yetkisi platform admini veya ilgili şirketin `COMPANY_ADMIN` üyesindedir. Yayımlama `LIVE` yapar ve aynı restoran/dilde önceki canlı sürümü `ARCHIVED` eder.
- Yükleme limiti `menu_upload_limits` kaydında otoritedir. Periyot UTC ay başlangıcıdır. Başarılı yükleme kullanımı artırır; aynı UTC periyodunda PDF reddi bir kredi iade eder. Dosya/DB hatasında geçici dosya temizlenir.
- Dosya cevapları/fonksiyon DTO'ları fiziksel `filePath` vermez. PDF/logo sunucuda depolanır ve güvenli relative/opaque dosya adıyla çözülür.
- Logo yalnız multipart endpoint ile, PNG/JPEG/WEBP ve en fazla 2 MB kabul eder; host `storage/logos` bind mount'unda kalır.
- `restaurant_slugs` güncel, tarihsel ve rezerve edilen slug'ların otoritesidir. Eski slug API'si permanent redirect (`301` info/logo, `308` open/pdf) ve canonical URL verir.
- Aktif restoranın yalnızca `LIVE` dil menüleri public olarak listelenir.

## Public API ve sayfa

- UI: `GET /qr/menu/{slug}`
- Metadata: `GET /api/public/menus/{slug}?visitId=...`
- Menü metadata: `GET /api/public/menus/{slug}/open?lang=tr&visitId=...`
- PDF stream: `GET /api/public/menus/{slug}/pdf?lang=tr&visitId=...`
- Logo stream: `GET /api/public/menus/{slug}/logo`

PDF yanıtı inline, `application/pdf`, `private, no-store`; fiziksel depolama yolu dışarı verilmez. UI doğrudan PDF endpointini açar. `open` endpointi geriye uyumlu metadata sözleşmesidir.

## Uygulama API grupları

| Grup | Ana route'lar |
|---|---|
| Auth | `POST /api/auth/login`, `POST /api/auth/logout`, `POST /api/auth/register`, `POST /api/auth/refresh`, `POST /api/auth/forgot-password`, `POST /api/auth/reset-password`, `POST /api/auth/change-password`, `POST /api/auth/verify-email`, `POST /api/auth/request-verification-code` |
| Company | `GET /api/companies`; `GET/POST/DELETE /api/companies/{companyId}/users...`; `/api/companies/{companyId}/restaurant-users...` |
| Restaurant | `POST /api/restaurants`; `GET /api/restaurants/company/{companyId}`; `GET /api/restaurants/{id}`; `POST .../slug-change`; `POST .../logo/upload`; `GET .../qr` |
| Menu | `POST /api/menus/upload`; `GET /api/menus/restaurant/{id}`; `POST /api/menus/{id}/approve|publish|reject` |
| Admin | `/api/admin/dashboard`, `/companies`, `/users`, `/restaurants`, `/pdf-approvals`, `/slug-change-requests`, `/audit-logs` |
| Health | `GET /api/health`, `GET /api/info`, `GET /actuator/health` |

Pagination cevapları `items`, `page`, `size`, `totalElements`, `totalPages`, `first`, `last` içerir; `size` 100 ile sınırlandırılır.

## Analytics, oturum ve rate limiting

- `LANDING_VIEW` başarılı public metadata çağrısında, `MENU_OPEN` geçerli canlı PDF'yi açan `open` veya `pdf` çağrısında kaydedilir.
- İstemci `visitId` localStorage ile üretir. Aynı event/restoran/dil/visit/gün için tekrar kaydı engellenir; `visitId` yoksa dedupe yapılamaz.
- Dashboard açık/landing ve conversion değerlerini gösterir. `visitId` bulunan veride conversion, aynı restoran ve gün içinde landing sonrası menu açan benzersiz ziyaretlerdir; benzersiz landing yoksa ham event oranına düşer.
- IP alanı SHA-256 hash olarak analytics'te tutulur; ziyaretçi kimlik sistemi değildir.
- JWT Redis'te aktif olmalıdır. Logout aktif tokenı siler ve kalan ömrü boyunca blacklist eder. Şifre değişikliği/reset tüm aktif token indeksini iptal eder. Frontend logout sunucu çağrısı başarısız olsa bile local `sessionStorage` oturumunu temizler.
- Uygulama filtresi IP + endpoint anahtarına 60 saniyelik Redis penceresi uygular: login/email 5, public 60, PDF 10. Redis hatası 503'tür. Nginx ayrıca IP bazlı auth 5/dk, PDF 10/dk, API 100/sn ve PDF eşzamanlı/transfer sınırı uygular. Ortamındaki `RATE_LIMIT_*` değerleri şu an Java limit sabitlerini değiştirmez.

## Audit

Başarılı login/logout, başarısız login, şirket/kullanıcı/restoran ataması, restoran/PDF/slug durum değişiklikleri, upload/publish/logo ve password işlemleri DB `audit_logs` kaydı ile izlenir. Ayrıntılar yapılandırılmış `oldState/newState/metadata` içerir; password/token/secret alanları redakte edilir. `storage/logs/audit.log` ayrıca yalnız local/MVP profile'ında operasyonel log görünürlüğü sağlar.

## Frontend release sürümü

Frontend sürümünün tek kaynağı `frontend/package.json` içindeki `version` alanıdır (`0.0.1` ile başlar). Vite bu değeri `__APP_VERSION__` build-time sabitine çevirir; footer'a aynı sabit basılır. Frontend kodu veya UI dokümantasyonu değiştiren **her geliştirme**, release öncesi en az patch artırmalıdır:

```bash
cd frontend
npm version patch --no-git-tag-version
```

Bir sonraki küçük release `0.0.2` olmalıdır. Manifest ile `package-lock.json` birlikte commit edilir; sürüm bağımsız bir ikinci dosyada kopyalanmaz.

## Kalite kapıları

```bash
# Tekil Java 21 + backend + frontend gate
bash scripts/quality-gates.sh

# Sadece backend
mvn -B clean verify

# Sadece frontend
cd frontend
npm ci
npm test -- --run
npm run lint
npm run build

# Docker gerekiyorsa gerçek Compose + Playwright
cd frontend
npm run test:e2e
```

16 Aralık 2026 kanıtı: `scripts/quality-gates.sh` geçti. Backend 170 test raporladı; 168 çalıştı ve 2 Docker/Testcontainers testi daemon olmadığı için skipped. Frontend 14 dosyada 34 test geçti; type/lint ve production build geçti. Compose config ve script shell syntax kontrolleri geçti. `npm run test:e2e`, Docker daemon yokluğu nedeniyle **SKIPPED (not passed)** çıktı verdi; bu sonuç browser/Compose kabulü değildir. Ayrıntı: [docs/quality-gates.md](docs/quality-gates.md).

## Operasyon ve kapsam

- Flyway migration'ları uygulama başlangıcında çalışır (`V001`–`V014`).
- Backup: `bash scripts/backup-db.sh`
- Restore: `bash scripts/restore-db.sh <yedek.sql.gz>`
- Deploy: `.github/workflows/deploy.yml`, production GitHub Environment ve `main` korumaları. Komutlar ve rollback: [deployment runbook](docs/deployment-runbook.md).
- Detaylı iş kuralları: [docs/business/qr-menu-business-handbook.md](docs/business/qr-menu-business-handbook.md)
- Yol haritası ve future scope: [qr_menu_project_roadmap.md](qr_menu_project_roadmap.md)
- Admin kabul kayıtları: [docs/admin-panel](docs/admin-panel)
- Public kabul kayıtları: [docs/public-landing](docs/public-landing)

## Kabul notu

Otomatik/backend/frontend kabulü mevcut kanıtla geçmiştir. Gerçek Docker stack, browser E2E, VPS smoke ve production TLS uçtan uca kabulü çalıştırılmadığı için açık kapıdır; Docker daemon açıldığında tekrar çalıştırılmalıdır. External object storage/CDN, gerçek e-posta, production operasyonel gözlemlenebilirlik ve gerçek TLS/VPS dağıtımı mevcut MVP kapsamı dışıdır veya henüz doğrulanmamıştır.
