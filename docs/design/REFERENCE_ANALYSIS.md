# Design Reference Analysis — FocusGuard Visual System

**Date:** 2026-11-28  
**Device Sampled:** Vivo V2355 (`1080x2408`, ~3.0x / 360dp width)  
**Reference Sources:** Installed Alarmy app (`droom.sleepIfUCan`, 8 screenshots in gitignored `design/reference/`) + attached `"Session"` dial reference image.  
**Compliance:** No Alarmy logos, illustrations, strings, layouts, APKs, or font files are copied. All icons, sounds, dial canvas geometry, and bundled OFL fonts (`Plus Jakarta Sans`, `JetBrains Mono`) are original/open-licensed.

---

## 1. Sampled Alarmy Dark Palette & Contrast Analysis (`tools/design/extract_palette.py`)

| Role in Reference | Measured Hex | RGB | WCAG CR vs `#08080A` | Decision for FocusGuard Own Palette |
|---|---|---|---|---|
| Canvas Background | `#08080A` | `(8, 8, 10)` | `1.00:1` | Adopt deep obsidian `#08080A` (+ `#000000` optional AMOLED switch) |
| Surface Level 1 (cards / rows) | `#18181A` | `(24, 24, 26)` | `1.13:1` | Adopt `#16171B` with subtle `1dp` `#26272E` border |
| Surface Level 2 (elevated cards / pickers) | `#242428` / `#26262A` | `(38, 38, 42)` | `1.33:1` | Adopt `#212228` for dialogs, inner profile tiles, active strips |
| Surface Level 3 (bottom bar / pressed chip) | `#1C1E26` / `#2E323C` | `(46, 50, 60)` | `1.56:1` | Adopt `#2A2C34` for subtle border / chip press states |
| Hairline Divider | `#232327` | `(35, 35, 39)` | `1.28:1` | Use `#24252C` / `#08080A` `1dp` gap hairlines between grouped rows |
| Primary Text | `#FEFEFE` | `(254, 254, 254)` | `19.84:1` | Adopt crisp `#F7F8FA` (`>= 18:1` on surface, zero halation) |
| Secondary Text | `#D4D4D8` | `(212, 212, 216)` | `13.54:1` | Adopt `#C4C6D0` (`>= 10:1` vs `#16171B`) |
| Muted / Tertiary Text | `#70707A` / `#8C8C90` | `(112, 112, 122)` | `4.09:1` / `5.8:1` | **Upgrade to `#8E92A0`** (`6.26:1` vs `#08080A`, `5.55:1` vs `#16171B`) so ALL labels clear WCAG AA `>= 4.5:1` |
| Disabled Text | — | — | — | `#7C808D` (`4.75:1` vs `#08080A` / `#16171B` threshold `>= 4.5:1`) |
| Brand Accent (toggles / active state) | `#2CBCE0` / `#2DBDE0` | `(44, 188, 224)` | `8.93:1` | FocusGuard primary accent **`#2EC4E6`** (`CR = 9.57:1` vs `#08080A`; dark `#04151B` on-accent `CR = 10.6:1`) |
| Semantic Success / Active Protection | `#4ADE80` | `(74, 222, 128)` | `11.3:1` | Adopt `#34D399` (`CR = 10.3:1` vs `#08080A`) |
| Semantic Warning | — | — | — | Adopt `#FBBF24` (`CR = 12.1:1` vs `#08080A`) |
| Semantic Danger / CTA Alert | `#FC304C` | `(252, 48, 76)` | `5.40:1` | Reserve `#FB415B` (`CR = 5.65:1` vs `#08080A`) strictly for danger/block alerts |

---

## 2. Structural & Typography Measurements (`alarmy_settings.png`, `1080x2408` @ `3.0x`)

- **Spacing Grid:** `4dp` base unit (`8dp` chip gaps, `12dp` inner padding, `16dp` outer horizontal gutter, `14–16dp` vertical separation bands between row groups).
- **Corner Radii:** Rounded profile/hero containers `20dp`; standard cards/sheets `16dp`; nested tiles `12dp`; pill buttons/toggles `999dp`.
- **Row Heights:**
  - Compact grouped toggle row: `52–56dp`
  - Single-line navigation row: `~68dp` (`206px` measured)
  - Two-line subtitle row: `~92–112dp` (`335px` measured)
  - Hairline separator inside cards: `1dp`
- **Icons & Toggles:** Leading rounded-badge/glyph icons `20–24dp` (`1.75dp` stroke feel); pill switches `48x28dp` with crisp high-contrast `#FEFEFE` thumb over accent track `#2EC4E6` (ON) vs `#2E303A` (OFF).
- **Type Scale & Fonts:**
  - Geometric humanist sans (`Plus Jakarta Sans` OFL, weights `400/500/600/700`) for headers (`22–28sp` bold, `-0.3sp` tight tracking on titles) and crisp `15sp` SemiBold row titles + `13sp` Normal subtitles.
  - Monospace tabular figures (`JetBrains Mono` OFL + `fontFeatureSettings = "tnum"`) for dial numerals, active timers, streaks, and `H:MM` readouts so digits never jitter horizontally while scrubbing.

---

## 3. Dial Reference Analysis (Attached "Session" Image + Principles)

What works in the `"Session"` dial image (translating structure only, swapping orange palette for FocusGuard `#08080A` + `#2EC4E6`):
1. **Concentric Layer Hierarchy:**
   - Outer thin track ring carrying subtle **5-minute/15-minute markers & numerals** (`0, 15, 30, 45`), anchored at top (`12 o'clock`).
   - **Darker sweep arc** wrapping around the perimeter track from `0` to the active angle, giving clear magnitude feedback without glowing neon clutter.
   - Inner **segmented tick ring**: crisp radial ticks around the full 360° (`1`-min minor ticks, emphasized `5`-min / `15`-min major ticks).
   - **Large elevated center disc** with crisp subtle perimeter hairline and centered **bold tabular `H:MM` digits**, clickable for fine-tune input, plus a low-alpha radial ambient glow (`Brush.radialGradient`, zero GPU heavy blur).
2. **FocusGuard Principles Borrowed vs Avoided:**
   - **Borrow:** Quiet obsidian canvas, crisp hierarchy between outer sweep track, radial tick ring, and centered digital disc; grouped single-column cards with generous vertical breathing room on Settings.
   - **Avoid:** Alarmy's promotional Pro upsell banners, emojis in headers, low-contrast `#70707A` footer text (`4.09:1` < 4.5:1), and hardcoded inline colors.

---

## 4. Technical Web Research Summary & Sources

1. **Dark/OLED Surface Layering & Splash Screen Continuity (`androidx.core:core-splashscreen`):**
   - Defer `Animatable` reads into `Modifier.graphicsLayer { ... }` and `Canvas` draw scopes so animation frames skip Composition and Layout phases (no frame drops).
   - Match `values/styles.xml` (`Theme.SplashScreen` `windowSplashScreenBackground`) with Compose root `MaterialTheme.colorScheme.background` to avoid launch flash.
   - *Source:* Android Developers Compose Phases & SplashScreen guide (`developer.android.com/develop/ui/compose/phases`, `developer.android.com/develop/ui/views/launch/splash-screen`).
2. **Android Tactile Haptics (`HapticFeedbackConstants` & `VibrationEffect.Composition`):**
   - `HapticFeedbackConstants.CLOCK_TICK` available since **API 21** (light radial tick); `CONFIRM` / `REJECT` added in **API 30**; `SEGMENT_TICK` added in **API 34** (with clean fallback to `CLOCK_TICK` / `KEYBOARD_TAP` on API 26–33).
   - `VibrationEffect.startComposition()` with `PRIMITIVE_TICK` / `PRIMITIVE_CLICK` added in **API 31** (capability-checked via `Vibrator.areAllPrimitivesSupported()` before invoking on API 31+, falling back to View `HapticFeedbackConstants` on older devices / `minSdk 26`).
   - *Source:* Android Developers Haptics & `HapticFeedbackConstants` (`developer.android.com/reference/android/view/HapticFeedbackConstants`, `developer.android.com/develop/ui/views/haptics/custom-haptic-effects`).
3. **Low-Latency UI Audio (`SoundPool` + `USAGE_ASSISTANCE_SONIFICATION`):**
   - `SoundPool.Builder()` configured with `AudioAttributes.USAGE_ASSISTANCE_SONIFICATION` + `CONTENT_TYPE_SONIFICATION` mixes UI clicks cleanly alongside music/podcasts without requesting or stealing AudioFocus.
   - Wait for `setOnLoadCompleteListener`, keep tiny short `.ogg` clips (`< 20KB`), modulate pitch via `rate` (`0.9f..1.25f`), and check `AudioManager.getRingerMode()` (`RINGER_MODE_NORMAL`) + user preference before playing.
   - *Source:* Android Developers `SoundPool` & `AudioAttributes` (`developer.android.com/reference/android/media/SoundPool`).
