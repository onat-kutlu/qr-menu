# Admin Paneli — Faz 1: Backend Güvenlik ve Tenant İzolasyonu

## Implemented contract

- Spring Security stateless; JWT signature/expiry + Redis active key + blacklist zorunludur.
- Authentication principal DB kullanıcı ID'sidir; filtre global rolü her istekte DB `global_role` ve aktif durumundan yeniden çözer.
- `company_users.role` yalnız `COMPANY_ADMIN`/`COMPANY_USER`; platform membership rolü kabul edilmez.
- Platform endpointleri `ADMIN`/`SUPER_ADMIN`; create/deactivate/user role gibi hassas işlemler `SUPER_ADMIN`.
- Şirket okuma membership veya platform admini gerektirir. Şirket yöneticisi tam company restaurant erişimi; `COMPANY_USER` açık `VIEW_*`/`UPLOAD_MENU` assignment izni alır.
- Logout aynı token'ı revoke/blacklist eder; change/reset password tüm aktif JWT'leri revocation eder.

## Üretim korumaları

- 401/403 yapılandırılmış JSON response'tur.
- Backend rate limiting: login 5/IP+email, public 60/IP+key, PDF 10/IP+key; 60 sn Redis window, Redis yoksa 503.
- Trusted proxy CIDR yalnız `X-Forwarded-For` çözümlemesinde kabul edilir.
- CORS yapılandırması environment'tan okunur; public/health/auth allowlist, diğer istekler authenticated'tir.

## Acceptance evidence

`ApiAuthorizationRoleMatrixTest` 48 case ve auth/company/restaurant/rate/JWT testleri geçti. E2E logout replay testleri yazıldı fakat Docker olmadığı için **not executed**.

## Açık üretim kapısı

- Preprod/prod yalnız HTTPS/TLS modunda.
- `application-prod.yml` backend SSL kapalı tutulur; production TLS
  `nginx-tls.conf` tarafından public katmanda sonlandırılır ve internal backend
  upstream HTTP kalır.
