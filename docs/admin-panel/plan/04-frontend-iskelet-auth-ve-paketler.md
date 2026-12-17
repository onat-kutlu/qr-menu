# Admin Paneli — Faz 4: Frontend İskele ve Auth

## Uygulama

- React 18, Vite 6, TypeScript 5.8, React Router 6.
- React Query; Zustand `sessionStorage` auth state.
- Axios same-origin `/api`, Authorization interceptor, 401'de session temizleme/login yönlendirme.
- Platform routing `/dashboard...` `PlatformRoute`; company workspace `/dashboard/company...`.

## Oturum davranışı

- Login response içinde `token`, `highestRole`, company membership listesi bulunur.
- `highestRole` UI convenience'dir; backend her istekte DB otoritesini çözer.
- Logout sunucuya `/api/auth/logout` çağırır; response başarısız olsa da finally içinde session temizlenir.
- Server logout tokenı Redis'ten siler/blacklist eder. Password change/reset tüm session'ları revoke eder.

## Doğrulama

```bash
cd frontend
npm ci
npm test -- --run
npm run lint
npm run build
```

2026-12-16: 14 test dosyası / 34 test geçti, lint/type ve production build geçti. Gerçek login E2E Docker daemon olmadığı için **not executed**.

## Kabul

- [x] Public route login olmadan çalışır.
- [x] Protected route anonim kullanıcıyı login'e, company kullanıcısını platform route'tan company dashboard'a yönlendirir.
- [x] `SUPER_ADMIN`/`ADMIN` platform authority; membership company role UI seçimi için ayrı tutulur.
- [ ] Browser session replay E2E yeniden çalıştırılmalı.
