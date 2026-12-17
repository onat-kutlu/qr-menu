# Public Landing Mobil Manuel Testi

**Not executed on 2026-12-16:** Docker daemon unavailable. Every box is intentionally open.

1. [ ] Start disposable Compose stack and open `/qr/menu/{activeSlug}`.
2. [ ] 320–430 px widths: no horizontal overflow; restaurant/contact text wraps.
3. [ ] Logo loads from opaque endpoint; initials fallback renders when absent.
4. [ ] Only `LIVE` languages show.
5. [ ] Menu link opens inline PDF in same tab with visit ID and no physical path.
6. [ ] Historical slug redirects permanently and browser URL becomes canonical.
7. [ ] Inactive/unknown restaurant and no-live-menu states are clear.
8. [ ] Turkish/English UI switch works; file content/language are unchanged.
9. [ ] Repeated same visit does not duplicate same event/restaurant/language/day.
10. [ ] Network responses show public/PDF rate-limit behavior and no storage paths.
11. [ ] Safari iPhone and Chrome Android smoke.

MVP IP/HTTP only tests transport on a temporary mode. Production acceptance additionally requires real domain, TLS, HTTPS redirect/HSTS and VPS smoke.
