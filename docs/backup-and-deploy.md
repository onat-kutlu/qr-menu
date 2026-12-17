# Modül 12 — Logging, Backup ve Deploy

> **Güncel deployment için tek kaynak:** [deployment-runbook.md](deployment-runbook.md). Bu dokümandaki deployment değerleri geçmiş/topoloji referansıdır; operasyon komutları için yalnız runbook kullanılmalıdır. Current VPS modu port 80'tir, 8081 değildir.

## Amaç

Bu doküman, uygulamanın günlük log üretimini, PostgreSQL yedekleme/restore akışını ve SSH tabanlı deploy sürecini açıklar.

## 1. Çalıştırma

```bash
cp .env.example .env

docker compose up -d --build
```

## 2. Log Yönetimi

MVP/local Logback profilleri şu dosyaları üretir:

- `storage/logs/app.log`
- `storage/logs/error.log`
- `storage/logs/audit.log`

Bu dosyalar günlük olarak `app-YYYY-MM-DD.i.log.gz`, `error-YYYY-MM-DD.i.log.gz` ve `audit-YYYY-MM-DD.i.log.gz` formatında rotate edilir.

`preprod,prod` profilinde ayrı `audit.log` appender'ı etkin değildir; audit
bilgisi `audit_logs` veritabanı tablosunda kalır ve uygulama loglarına da yazılabilir.
DB audit kaydı değişiklik old/new state metadata içerir ve
password/token/secret alanlarını redakte eder.

### Log görüntüleme

```bash
tail -f storage/logs/app.log
tail -f storage/logs/error.log
```

## 3. PostgreSQL Backup

```bash
chmod +x scripts/backup-db.sh
bash scripts/backup-db.sh
```

Yedek dosyaları şu klasörde bulunur:

```text
/storage/backups/postgres/
```

Varsayılan biçim:

```text
qrmenu-YYYY-MM-DD_HH-MM-SS.sql.gz
```

Script `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `DB_HOST`,
`BACKUP_DIR` ve `BACKUP_RETENTION_DAYS` environment değerlerini kullanır.
Varsayılan retention 30 gündür. Deploy öncesi yedek, host tarafında
`scripts/deploy.sh` tarafından alınır.

## 4. PostgreSQL Restore

```bash
bash scripts/restore-db.sh /storage/backups/postgres/qrmenu-2025-01-01_00-00-00.sql.gz
```

## 5. Deployment

GitHub Actions workflow dosyası:

```text
.github/workflows/deploy.yml
```

Aşağıdaki GitHub secrets tanımlanmalıdır:

- `VPS_HOST`
- `VPS_USER`
- `SSH_PRIVATE_KEY`

VPS tarafında `.env` dosyasını deploy kullanıcısının ana dizinine koymak gerekir.
GitHub Actions bu dosyayı uygulama dizinine `0600` izinleriyle kopyalar; secrets
repository veya workflow dosyasında tutulmamalıdır.

Deploy öncesi kontrol:

```bash
chmod +x scripts/*.sh
SPRING_PROFILE=mvp ./scripts/preflight.sh
```

Kalite kontrolü:

```bash
bash scripts/quality-gates.sh
docker compose config --quiet
```

2026-12-17 kanıtı: combined Java 21/non-Docker gate geçti; Maven 170 test
bildirdi (168 executed, 2 Docker skipped), frontend 39/39 test geçti, lint/type
ve build geçti. Compose config ve script syntax kontrolleri geçti. Playwright
E2E Docker daemon olmadığı için **SKIPPED (not passed)** çıktı verdi.

### Temporary IP/HTTP MVP mode

Mevcut VPS IP testi yalnızca geçici bir test modu olarak desteklenir:

```dotenv
SPRING_PROFILE=mvp
DEPLOY_MODE=temporary-ip-http
PUBLIC_SCHEME=http
NGINX_HTTP_PORT=80
SMOKE_BASE_URL=http://127.0.0.1:80
NGINX_CONFIG_FILE=./nginx.conf
```

Bu mod preflight tarafından açıkça uyarıyla raporlanır. Production veya preprod
profillerinde IP/HTTP seçimi reddedilir.

### Production/preprod TLS mode

Production ve preprod için aşağıdaki değerler zorunludur:

```dotenv
SPRING_PROFILE=prod
DEPLOY_MODE=tls
PUBLIC_SCHEME=https
APP_DOMAIN=menu.example.com
NGINX_CONFIG_FILE=./nginx-tls.conf
TLS_CERT_DIR=./storage/tls
NGINX_HTTP_PORT=80
NGINX_HTTPS_PORT=443
CORS_ALLOWED_ORIGINS=https://menu.example.com
SMOKE_BASE_URL=
```

`TLS_CERT_DIR` içinde sertifika zinciri `fullchain.pem`, ona ait private key de
`privkey.pem` adıyla bulunmalıdır. Sembolik bağlantı yerine gerçek PEM dosyaları
kullanın. Preflight, geçerli DNS adı, sertifika süresi, PEM biçimi ve
sertifika/private-key eşleşmesini doğrular. `nginx-tls.conf` HTTP trafiğini
HTTPS'e yönlendirir ve HSTS uygular.

`JWT_SECRET_KEY` en az 64, `DB_PASSWORD` ve `ADMIN_PASSWORD` en az 16 karakter
olmalıdır. Placeholder ve bilinen zayıf development değerleri profili `local`
dışında reddedilir.

Production TLS public Nginx katmanında sonlandırılır. `nginx-tls.conf` HTTPS,
HTTP→HTTPS redirect ve HSTS sağlar; backend Docker internal ağında HTTP ile
yalnızca Nginx upstream'ine hizmet verir. Bu nedenle `application-prod.yml`
içinde backend server SSL kapalıdır. Gerçek TLS/VPS smoke çalıştırılmadan
production kabulü yine verilmemelidir.

Deploy sonrasında `scripts/deploy-smoke.sh` Nginx health, frontend, HTTPS
yönlendirmesi ve HSTS kontrollerini çalıştırır. Hata durumunda deploy scripti
çalışan servislerin durumunu ve son 200 log satırını çıkarır, güncelleme öncesi
Git revision'ına döner ve rollback sonrası smoke test çalıştırır. Veritabanı
rollback otomatik yapılmaz; deploy öncesi alınan `pg_dump` yedeği kullanılır.

### GitHub production approval and branch protection

Repository **Settings → Environments** altında `production` environment
oluşturun:

1. **Required reviewers** ile en az bir onaylayıcı tanımlayın.
2. **Deployment branches and tags** kuralını yalnızca `main` olarak seçin.
3. Environment secrets olarak `VPS_HOST`, `VPS_USER` ve `SSH_PRIVATE_KEY`
   değerlerini ekleyin.

Repository branch protection/ruleset ayarında `main` için pull request, gerekli
status checks ve force-push engeli etkinleştirin. Workflow hem GitHub
Environment kullanır hem de production job'u `refs/heads/main` dışında
çalıştırmaz. Environment/branch protection ayarları repository ayarı olduğu için
workflow dosyasından otomatik uygulanmaz; değişikliklerden önce bir repository
yöneticisi tarafından doğrulanmalıdır.

## 6. Uptime ve Health

- Backend health: `http://localhost:8080/actuator/health`
- API health: `http://localhost:8080/api/health`
- Nginx health: `http://localhost:8081/health` (varsayılan host portu)

## 7. Notlar

- Yedekler `BACKUP_RETENTION_DAYS` değeri ile otomatik temizlenir.
- PreProd için R2/Cloudflare entegrasyonu ileride eklenebilir.
- Menü, logo ve backup host bind mount'ları `storage/` altındadır; logo
  container yeniden oluşturulduğunda `storage/logos` üzerinden kalıcıdır.
- Gerçek Docker/VPS/TLS run yapılmadan backup/deploy runtime kabulü verilmez.
