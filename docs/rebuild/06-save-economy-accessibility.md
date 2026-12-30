# 06 — Save, economy integrity, accessibility, i18n

- Versioned save v2: atomic write + backup + checksum + migration from v5
  SharedPreferences (all 24 legacy keys mapped, tested with fixtures).
  Export/import save file (offline backup), corruption recovery to backup,
  reset keeps name+settings (v5 behavior preserved).
- Economy integrity: single ledger for coins/gems, every grant/spend logged
  in debug, achievements/daily/cup rewards exactly-once (property-tested),
  no negative balance, tuning/vehicle ownership monotonic.
- i18n: string catalog fa (primary) + en (full), locale switch in settings,
  Persian digits/decimal in fa, Latin digits in en, RTL/LTR layouts both
  screenshot-verified, Vazirmatn subset + fallback.
- Accessibility: colorblind palettes, high-contrast HUD, reduced motion/
  flash, pedal size/position (left-handed swap), sensitivity profiles,
  text scale, gamepad + keyboard support, haptics/sound independent toggles,
  pause on focus loss, no time-pressure menus.
- Privacy: no network permission, no analytics, no ads; only VIBRATE.
