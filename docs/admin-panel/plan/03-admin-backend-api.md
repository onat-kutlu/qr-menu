# Admin Paneli — Faz 3: Admin Backend API

## Platform API

- `GET /api/admin/dashboard`
- `/api/admin/companies`: liste/detay/create/status/deactivate
- `/api/admin/users`: liste/detay/create/deactivate/rol
- `/api/admin/restaurants`: liste/detay/status+kota; `/approvals` approve/reject
- `/api/admin/pdf-approvals`: liste, preview, approve, reject
- `/api/admin/slug-change-requests`: liste, approve
- `/api/admin/audit-logs`: filtreli pagination

## Company API

- `/api/companies` membership görünürlüğü; create yalnız `SUPER_ADMIN`.
- `/api/companies/{companyId}/users`: membership okuma; company admin kullanıcı oluşturma.
- `/api/companies/{companyId}/restaurant-users`: assignment/list/permission/update/deactivate.
- `/api/restaurants`: company admin create; authenticated scoped read/QR/logo/slug request.
- `/api/menus`: multipart upload, scoped read, platform approve/reject, platform/company-admin publish.

## Response contract

Tüm başarı cevapları `ApiResponse`; public/protected hata kodları standarttır. Listeler `items/page/size/totalElements/totalPages/first/last`; size backend'de 100'e kısılır. Sort whitelist: `name`, `slug`, `createdAt`, `updatedAt`, `status`, `email`.

## Authority matrix

- `ADMIN`: platform list/read + company status/restaurant status-quota/restaurant-PDF-slug approvals + publish.
- `SUPER_ADMIN`: ADMIN yetkileri + company/user create, deactivate, company membership role.
- `COMPANY_ADMIN`: kendi şirketindeki create/read/upload/assignment/publish işlemleri.
- `ADMIN`/`SUPER_ADMIN`: restaurant assignment API'sini platform bypass üzerinden yönetebilir; bu deneme company user create endpointinin member-only `COMPANY_ADMIN` guard'ından ayrıdır.
- `COMPANY_USER`: yalnız restaurant assignment izinleri; platform onayı yok.

## Evidence / kabul

- 48 authorization matrix test case'i dahil backend suite geçti.
- `PageResponse` ve mutation/audit/service testleri geçti.
- `PUT` ve `PATCH` assignment güncellemesi, `DELETE` ise deactivate semantiğidir.
- Gerçek HTTP/Docker smoke bu aşamada çalıştırılmadı; açılışta `SKIPPED (not passed)` olmalıdır.
