# Admin Paneli — Faz 5: Dashboard ve Listeler

## Route'lar

Platform: `/dashboard`, `/dashboard/companies`, `/users`, `/restaurants`, `/approvals`, `/analytics`, `/audit`.

Company: `/dashboard/company`, `/users`, `/restaurants`, `/menus`, `/qr`.

## Gerçek API bağlantıları

Dashboard; company/user/restaurant listeleri; restaurant/PDF approval; slug approval; audit; company users/assignments; menus ve QR ekranları API client üzerinden çalışır. Search/filter/pagination parametreleri ilgili admin endpointlere aktarılır.

Company workspace seçili company ID'yi kullanıcı bazlı localStorage'da tutar. Membership listesi session response'tan gelir; restaurant listesi seçilen şirket API'sinden yeniden çekilir.

## Görsel/read contract

- Platform rol gösteriminde yalnız `global_role` otoritedir; membership yokluğu platform adminini `COMPANY_USER` yapmaz.
- PDF/restaurant response'ları opaque; `filePath` UI'ya gelmez.
- Analytics sayfası günlük event summary ve top restaurant verisi gösterir.
- `ResourceTable`, pagination, loading/error/empty state component testleri vardır.

## Evidence

34 frontend test geçti; frontend build/type gate geçti. Component testleri gerçek Docker backend yerine mocked API contract'ı doğrular. Browser UI smoke **not executed** (Docker daemon unavailable).

## Kabul

- [x] Tüm mevcut ekranlar gerçek backend endpointlerine bağlıdır.
- [x] Platform/company route ayrımı testlidir.
- [x] Listelerde pagination/search/filter vardır.
- [ ] E2E responsive/browser smoke açık.
