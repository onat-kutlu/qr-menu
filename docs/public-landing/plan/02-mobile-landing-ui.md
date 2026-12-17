# Public Landing — Faz 2: Mobil UI

## Current screen

`/qr/menu/:slug` is anonymous and responsive. It renders:

- Restaurant name, address, phone.
- Persisted opaque logo endpoint, otherwise initials.
- Only languages having `LIVE` menus.
- Same-tab links to direct PDF stream.
- Loading/error/no-menu states and Turkish/English interface switch.

The browser creates a stable random `visitId` in localStorage and adds it to metadata/PDF queries. Historical API redirect data causes canonical React route history replacement.

## Acceptance

Automated PublicLanding component tests cover 12 scenarios including canonical aliasing, visit ID, no menu, missing logo and links. Frontend 34/34 tests and build passed.

Manual mobile viewport/device acceptance is **not executed**. Run Safari/Chrome devices only after Docker stack or disposable E2E target is running.
