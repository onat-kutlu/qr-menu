# Deployment runbook

Bu dosya canlı QR Menu deployment'ının tek operasyon kaynağıdır. Mevcut mod geçici IP/HTTP `mvp` modudur ve public port **80** üzerinden çalışır. **8081 mevcut deploy portu değildir.**

## Sahiplik ve ön koşullar

- Deploy kullanıcısı: `deploy` (GitHub secret `VPS_USER`).
- Uygulama: `/opt/qr-menu`.
- Release dalı: `main`.
- Deploy kullanıcısı `/opt/qr-menu` üzerinde yazma, Docker Compose v2 kullanma ve `~/.env` dosyasını okuma yetkisine sahip olmalıdır.
- GitHub Environment `production` secrets: `VPS_HOST`, `VPS_USER`, `SSH_PRIVATE_KEY`.
- Port: HTTP 80. Backend 8080, PostgreSQL 5432 ve Redis 6379 loopback'tadır; frontend container 3000 portunu da yayınlar ancak dış erişim Nginx port 80 üzerinden yapılır.

## Gerekli `.env`

Kaynak şablon `.env.example`; canlı dosya `/home/deploy/.env` ve deploy sırasında `/opt/qr-menu/.env` (`0600`) olmalıdır. Secret değerleri repository'ye girmez.

| Grup | Zorunlu alanlar / güncel değerler |
|---|---|
| Profil ve erişim | `SPRING_PROFILE=mvp`, `DEPLOY_MODE=temporary-ip-http`, `PUBLIC_SCHEME=http`, `NGINX_CONFIG_FILE=./nginx.conf`, `NGINX_HTTP_PORT=80`, `SMOKE_BASE_URL=http://127.0.0.1:80` |
| Domain/CORS | `APP_DOMAIN=`; `CORS_ALLOWED_ORIGINS` güncel public HTTP origin'ini içermelidir |
| Veritabanı | `DB_NAME`, `DB_USER`, `DB_PASSWORD` (en az 16 karakter), `DB_HOST=localhost`, `DB_PORT=5432`, `DB_HOST_PORT=5432` |
| Redis/server | `REDIS_HOST=redis`, `REDIS_PORT=6379`, `SERVER_PORT=8080`, `SERVER_HOST_PORT=8080` |
| Kimlik/başlangıç | `JWT_SECRET_KEY` (en az 64 karakter), `JWT_EXPIRATION_HOURS`, `JWT_REFRESH_TOKEN_EXPIRATION_DAYS`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` (en az 16 karakter) |
| Depolama | `STORAGE_PATH=/app/storage`, `STORAGE_HOST_PATH=./storage`, upload/değer limitleri |
| Yedek | `BACKUP_DIR=storage/backups/postgres`, `BACKUP_RETENTION_DAYS=30` |
| İsteğe bağlı uygulama | App/e-posta/rate-limit/analytics alanlarının tam listesi `.env.example` ile eşit tutulmalıdır |

Başlamadan önce mevcut çalışma kopyası ve origin doğrulanmalıdır:

```bash
ssh deploy@VPS_HOST
cd /opt/qr-menu
test -f /home/deploy/.env
test -z "$(git status --porcelain --untracked-files=no)"
git fetch --prune origin main
git branch --show-current
git rev-parse HEAD
git rev-parse origin/main
git log -1 --oneline origin/main
```

`git branch --show-current` sonucu `main` ve hedef revision açıkça onaylanmış olmalıdır. Release commit'i `origin/main` dışında bir revision değildir.

## Release sırası

1. **Pull ve current commit kilitleme**

```bash
cd /opt/qr-menu
previous_sha="$(git rev-parse HEAD)"
target_sha="$(git rev-parse origin/main)"
git merge --ff-only "$target_sha"
test "$(git rev-parse HEAD)" = "$target_sha"
```

2. **Environment kopyalama ve preflight**

```bash
install -m 600 /home/deploy/.env /opt/qr-menu/.env
chmod +x scripts/*.sh
bash scripts/preflight.sh
docker compose config --quiet
```

3. **Yedek**

Yedek adını kaydedin:

```bash
docker compose up -d postgres redis
set -a
source ./.env
set +a
bash scripts/backup-db.sh
backup_file="$(find storage/backups/postgres -type f -name '*.sql.gz' -printf '%T@ %p\n' | sort -nr | head -1 | cut -d' ' -f2-)"
test -s "$backup_file"
printf 'Previous=%s Target=%s Backup=%s\n' "$previous_sha" "$target_sha" "$backup_file"
```

4. **Deploy ve otomatik smoke/rollback**

```bash
DEPLOY_PREVIOUS_SHA="$previous_sha" bash scripts/deploy.sh
```

Script preflight, yedek, build/recreate, container durumu ve HTTP smoke'u tekrar çalıştırır. Başarısızlıkta önceki commit'e otomatik kod rollback ve smoke dener; **veritabanını otomatik geri döndürmez**.

5. **Current commit ve servis durumu**

```bash
test "$(git rev-parse HEAD)" = "$target_sha"
git status --short
docker compose ps --all
bash scripts/deploy-smoke.sh
curl --fail --silent --show-error http://127.0.0.1:80/health
curl --fail --silent --show-error http://127.0.0.1:80/ | grep -Eo 'assets/[^"]+\.(js|css)' | sort -u
curl --fail --silent --show-error http://127.0.0.1:80/api/info
```

İlk `git rev-parse HEAD` beklenen commit ile eşleşmelidir. Çalışan bir stack'te 8081 kontrolü yapılmaz.

## Cache yenileme

Vite asset adları içerik hash'idir; `index.html` yeni asset adlarını göstermelidir. Deployment sonrası tarayıcı cache'i aşağıdaki sırayla kontrol edin:

1. Yeni/private pencerede `http://PUBLIC_HOST/` açın.
2. Network panelini açıp Disable cache ile hard refresh yapın.
3. Sayfanın yüklediği JS/CSS adlarını sunucudan dönen yeni adlarla karşılaştırın.
4. CDN mevcut değildir; CDN cache purge adımı çalıştırmayın. Asset eski ise yalnız frontend'i hash değişikliğiyle yeniden oluşturun:

```bash
docker compose build --no-cache frontend
docker compose up -d --no-deps --force-recreate frontend nginx
bash scripts/deploy-smoke.sh
```

## Browser smoke

İkincil/private tarayıcı oturumunda:

1. Port 80 ana sayfa ve `/login` açılır; footer sürüm etiketi görünür.
2. Düzen en az 320 px genişlikte yatay taşmaz; menü, form ve dropdown çalışır.
3. Geçerli admin hesabıyla giriş yapılır, doğru role ait navigasyon açılır.
4. Şirket/restoran tabloları ve slug tooltip'i klavye `Tab` ile açılır.
5. Onaylı bir public QR URL (`/qr/menu/{slug}`) açılır; dil düğmesi menüyü açar.
6. Browser console'da 4xx/5xx, mixed-content veya asset hatası yoktur.

## Migration başarısızlığı

Backend health başarısızsa Flyway ile ilgili migration varsayılmalıdır:

```bash
docker compose ps --all
docker compose logs --tail=300 --no-color backend
docker compose exec -T postgres pg_isready -U "$DB_USER" -d "$DB_NAME"
docker compose exec -T backend env | grep '^SPRING_'
```

- Migration başlatılmadan başarısız olduysa kod rollback yeterlidir; release tekrar denenmeden hata düzeltilmelidir.
- Migration kısmen/bütünüyle uygulandıysa code rollback yetmez. Backend'i durdurun, logları ve yedeği koruyun, sonra yalnız onaylı DB recovery planıyla restore edin:

```bash
docker compose stop backend
DB_NAME="$DB_NAME" DB_USER="$DB_USER" DB_PASSWORD="$DB_PASSWORD" DB_HOST=localhost \
  bash scripts/restore-db.sh "$backup_file"
```

Restore sonrası kod revision'ı, `flyway_schema_history`, uygulama health ve public smoke birlikte doğrulanır. İleri/geri migration'ı elle uydurmayın ve `flyway` tablosunu silmeyin.

## Manuel rollback

Otomatik rollback başarısızsa aynı `previous_sha` ve yedekle:

```bash
cd /opt/qr-menu
git cat-file -e "${previous_sha}^{commit}"
git reset --hard "$previous_sha"
docker compose config --quiet
docker compose up -d --build
bash scripts/deploy-smoke.sh
test "$(git rev-parse HEAD)" = "$previous_sha"
```

DB migration çalıştıysa yukarıdaki restore adımı gerektirir. Geçici migration düzeltmesi veya force-push yapmadan ekip onayıyla yeni bir ileri düzeltme release'i üretin.
