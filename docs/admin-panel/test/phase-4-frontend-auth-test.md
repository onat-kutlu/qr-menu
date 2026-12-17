# Faz 4 Testi — Frontend Auth

## Executed

```bash
cd frontend
npm test -- --run
npm run lint
npm run build
```

Result on 2026-12-16: **14 test files / 34 tests passed**; lint/type check and production build passed.

Verified components include protected/platform route, logout local cleanup on success/failure, admin navigation, login/session storage, role labels and company workspace behavior.

## Runtime semantics

- JWT stored in `sessionStorage` as part of login response.
- 401 clears session and navigates to `/login`.
- Logout calls server, then always clears local session in `finally`.
- `ADMIN`/`SUPER_ADMIN` use platform navigation; company roles use company navigation.

## Not executed

Real backend login, refresh, logout replay and browser route smoke require the disposable Docker stack. `npm run test:e2e` returned **SKIPPED (not passed)** due unavailable Docker daemon.
