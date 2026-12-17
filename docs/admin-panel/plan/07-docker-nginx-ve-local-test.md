# Admin Paneli — Faz 7: Docker, Nginx ve Lokal Test

## Topology

`postgres`, `redis`, `backend`, `frontend`, `nginx`. Postgres/Redis/backend host portları loopback'tur; frontend `3000`, Nginx varsayılan HTTP `8081`.

```bash
cp .env.example .env
docker compose config --quiet
docker compose up -d --build
docker compose ps
curl http://localhost:8081/health
curl http://localhost:8081/api/health
```

Nginx `/api/` ve auth/public PDF route'larını backend'e, `/qr/` ve `/` frontend'e yönlendirir. HTTPS config HTTP'yi 308 ile redirect eder ve HSTS uygular.

## Persisted state

Postgres/Redis named volumes; logs, menus, logos, backups host `storage/` bind mount'lardır. Logo yeniden container build/replace edildiğinde kaybolmamalıdır.

## Static evidence

- `docker compose config --quiet`: geçti.
- Script syntax: geçti.
- Backend/frontend Dockerfile'ları, healthcheck ve routing kodda mevcut.

## Runtime evidence

2026-12-16 Docker daemon erişilemedi. Bu nedenle `docker compose up`, image health, Nginx HTTP/browser smoke, logo persistence ve Playwright **SKIPPED (not passed)**. Daemon olmadan `[x]` kabulü verilmez.
