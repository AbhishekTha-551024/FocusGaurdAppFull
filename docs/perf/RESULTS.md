# FocusGuard release and size results

Vivo V2355, retail firmware. Part 3 is based on the committed Part 1 branch. The uncommitted Part 2 candidate was kept in its own worktree.

| Metric | Baseline | Part 3 |
|---|---:|---:|
| Signed release APK, same local test key | 4,652,994 bytes | Pending |
| Debug APK | 26,333,807 bytes | Pending |
| Cold-start median | 1,753 ms | UNTESTED |
| Screen-on idle CPU, 300 s | 5,910 ms | UNTESTED |
| Alarms/jobs delta | 0/0 | UNTESTED |
| PSS after five UI cycles | 153,389 → 203,473 KB | UNTESTED |
| Jank / p95 | 5.06% / 36 ms | UNTESTED |

- Release uses R8 and resource shrinking. The installed APK certificate matches the local debug-signing key. Test APKs remain non-debuggable and local.
- Removed the unused Google Fonts and Material Icons Extended dependencies at the original build file lines 127 and 129. The three unused font certificate arrays were the only resources removed. The bundled fonts and cues have live callers.
- R8 audit covers manifest components, Hilt, Room's generated database, reflection, Firestore models, and persisted WorkManager class names. Existing keep rules were retained.
- Baseline compressed leaders were `classes.dex` (3,296,578 B), `resources.arsc` (677,520 B), and the two bundled fonts (90,561 B and 79,125 B).
- Zero alarm/job growth in Part 0 gave no evidence for tuning worker scheduling in this part.
- Final release smoke, edge cases, scoped tests, and lint are pending.
- OEM background kills can interrupt protection. Android Safe Mode can suspend downloaded apps and their services.

## Baseline Profile

1. Deferred because the repository has one app module and no benchmark infrastructure.
2. Add a small benchmark module with a profileable, locally signed target.
3. Use a supported test device and collect cold launch, Home, Settings, picker, and Focus.
4. Package the profile and compare three cold launches and identical frame workloads with the same data.
5. Use 5–10% faster cold startup as a hypothesis to measure.

## Later

1. Replace Vivo coordinates with validated UI fixtures for each protection path.
2. Measure full event-to-overlay attach latency using matched monotonic timestamps.
3. Attribute startup and retained PSS to code paths before another performance pass.
