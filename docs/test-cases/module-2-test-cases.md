# Modül 2 — Auth, Company ve Roller

- Platform rolü yalnız `users.global_role`: `ADMIN`/`SUPER_ADMIN`.
- Membership rolü yalnız `COMPANY_ADMIN`/`COMPANY_USER`.
- Active JWT Redis key gerektirir; logout blacklist/revoke.
- Password change/reset tüm user token'larını revoke eder.
- Company/restaurant scope ve assignment izinleri servis katmanında zorunludur.
- Company User izinleri: `VIEW_RESTAURANT`, `VIEW_MENU`, `UPLOAD_MENU`, `VIEW_QR_CODE`.
- 48-case API authorization matrix dahil automated tests passed.
- Browser role E2E daemon olmadığı için **not executed**.
