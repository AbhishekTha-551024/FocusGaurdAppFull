# FocusGuard Agent Kit (Configured for `FocusGaurdAppFull`)

Everything is already installed and customized for `com.focusguard.app`:

| File / Folder | Type | How it is used |
|---|---|---|
| `AGENTS.md` | Rules | Always on (merged with repo invariants, `BACK -> overlay -> HOME`, `FG:*` tags, `.\gradlew.bat`). |
| `docs/PROTECTIONS.md` | Reference | Protection areas, timing thresholds, runtime pipeline, and confirmed VPN/DNS removal. |
| `docs/ARCHITECTURE-MAP.md` | Reference | Verified layer & package map for `app/src/main/java/com/focusguard/app/`, `admin-panel/`, `scripts/`. |
| `docs/prompts/_template.md` | Template | Standard task-brief template used by `task-brief`. |
| `docs/templates/` | Templates | Drop-in `CleanArchitectureKonsistTest.kt` (`com.focusguard.app`) and `detekt-focusguard.yml`. |
| `.agents/skills/*` | Skills | `/plan-first`, `/run-gates`, `/cleanup`, `/pre-release`, `/task-brief`, `/report-reviewer`, `/android-tdd`, `/adb-diagnostics`, `/session-learn`. |
| `.agents/workflows/*.bak` | Legacy backup | Archived legacy workflow files (migrated to `.agents/skills/*`). |
| `docs/agents/*` | Sub-agents | `code-reviewer.md`, `build-error-resolver.md`, `security-privacy-auditor.md`. |
| `.githooks/pre-commit` | Git hook | Active via `git config core.hooksPath .githooks`. |
