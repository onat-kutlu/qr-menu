# Public Landing Faz 2 Testi

## Automated evidence

PublicLandingPage's 12 Vitest cases passed within the 34-test frontend suite. They verify live languages, direct PDF links, visit IDs, missing logo initials, canonical alias, error/no-menu and accessibility-oriented output.

## Manual viewport matrix

- [ ] 320×568, 375×667, 390×844, 412×915.
- [ ] Safari iPhone; Chrome Android.
- [ ] Touch targets/long restaurant/address/phone; Turkish and English.
- [ ] Logo and initials layout; PDF opens same tab.
- [ ] No horizontal overflow or clipped language controls.

The manual matrix was **not executed** in the current run. Playwright mobile flow was also skipped because Docker daemon was unavailable.
