# FocusGuard Performance Baseline

Measured 2026-12-01 on Vivo V2355, 1080x2408, retail firmware, screen on.
Build was debug APK 1.0.0 installed with `adb install -r -d`; existing app data was retained.
FocusGuard was backgrounded for idle measurement. No date, time, package data, or protection setting was changed.

## Measurements

| Area | Result | Notes |
|---|---:|---|
| Cold start TotalTime | 1753 / 1746 / 1793 ms | Median 1753 ms; force-stop unbound accessibility each run; rebound 3/3 |
| Idle CPU time | 5910 ms / 300 s | About 1.97% of one core |
| Idle alarms / jobs delta | 0 / 0 | Package records |
| Battery CPU / wakelock delta | 0 / 0 | Batterystats checkin units |
| Idle memory | 153389 KB PSS | 1 activity, 8 views |
| After five UI cycles | 203473 KB PSS | 6 activities, 70 views; +50084 KB |
| UI jank | 257 frames; 5.06% | p90 32 ms; p95 36 ms; Vivo aggregate fallback |
| Debug APK | 26333807 bytes | Release UNTESTED because release signing is not configured |
| Accessibility events | content 3.22/s, windows 0.37/s, state 0.26/s | 59.92% interesting, 40.08% irrelevant packages |
| Root / tree / windows | 75 root calls | 0.21 lower-bound node visits/event; 34 lower-bound window scans |

## Handler timing evidence

| Stage | p50 / p95 |
|---|---:|
| Target app | 124340 / 371084 us |
| Launcher | 36733 / 39083 us |
| Active overlay | 12 / 29872 us |
| Multi-window | 4151 / 12240 us |
| System / window | 216 / 1073 us; 5 / 5166 us |

## Ranked hotspots

1. Target-app pipeline: 124 ms p50 and 371 ms p95. Estimated gain 60-180 ms/event; effort high.
2. Idle service CPU: 5.91 s in 300 s. Estimated gain 25-50% idle CPU; effort medium.
3. UI-cycle retention: +50 MB PSS, +5 activities, +62 views. Estimated gain 30-50 MB; effort medium.
4. Launcher pipeline: 36.7 ms p50 and 39.1 ms p95. Estimated gain 10-20 ms/event; effort high due protected timing paths.
5. Compose UI jank: 5.06%, p95 36 ms. Estimated gain 8-12 ms at p95; effort medium.

## Protection smoke reference

PASS: accessibility canary, launcher hold 5/5, neighbor holds 0/15 false blocks,
accessibility detail 2/2, device admin 2/2, Reels 5/5, supported browser 0/1 false blocks,
unsupported browser 1/1, and non-browser 0/1 false blocks.
App block is UNTESTED because the retained device data contains no blocked app.
