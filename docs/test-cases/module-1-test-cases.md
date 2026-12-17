# Modül 1 — Proje, Health ve Ortam

- `GET /api/health` ve `/api/info` publictir; `/actuator/health` public MVP endpointtir.
- Java 21 zorunludur; `quality-gates.sh` diğer major sürümleri reddeder.
- `mvn -B clean verify`, frontend test/lint/build gate'i geçmiştir.
- Compose config ve shell syntax geçmiştir.
- Temporary IP/HTTP yalnız MVP test modudur; preprod/prod TLS gate'i zorunludur.
- Docker/browser runtime 2026-12-16 tarihinde **not executed**.

Kanıt: [../quality-gates.md](../quality-gates.md).
