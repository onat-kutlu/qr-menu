# Admin Paneli — Faz 0: Kararlar ve Mevcut Durum

## Karar kaydı

- React 18 + Vite + TypeScript; browser API tabanı same-origin `/api`.
- Platform ekranları yalnız `SUPER_ADMIN`/`ADMIN`; şirket ekranları şirket membership'lerine bağlıdır.
- Platform yetkisi yalnız `users.global_role`; membership yalnız `COMPANY_ADMIN`/`COMPANY_USER`.
- Platform endpointleri `/api/admin/**`; şirket endpointleri `/api/companies/**`, `/api/restaurants/**`, `/api/menus/**`.
- JWT Redis aktif oturumu zorunludur; logout revoke + blacklist, frontend `sessionStorage` temizliği yapar.

## Current implementation

Plan fazları 0–8 tamamlanmıştır. `ADMIN` read/approval mutasyonları, `SUPER_ADMIN` hassas platform mutasyonları, company workspace ve public landing gerçek API'lere bağlıdır. `COMPANY_USER` restaurant assignment izinleriyle sınırlandırılır.

## Kanıt (2026-12-16)

- `bash scripts/quality-gates.sh`: geçti.
- Backend: 170 test, 0 failure/error, 2 Docker-skipped; 168 executed.
- Frontend: 14 dosya, 34 test geçti; type/lint/build geçti.
- Compose config ve shell syntax geçti.
- `npm run test:e2e`: **SKIPPED (not passed)**; Docker daemon yoktu.

## Kabul

- [x] Mimari ve route kararları koda uyuyor.
- [x] Rol ayrımı test ve migration'larla doğrulandı.
- [x] README/roadmap/handbook canonical davranışla hizalandı.
- [ ] Docker/browser VPS kabulü; yalnız daemon mevcutken yeniden çalıştırılacak.
