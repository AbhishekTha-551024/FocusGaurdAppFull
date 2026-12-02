# Task: <Short Title>

## GOAL
<One sentence describing the exact outcome.>

## CONTEXT
- Relevant files: <verify exact paths first>
- Current behavior: <what happens now>

## SCOPE
- Change ONLY: <list of allowed files/areas>

## DO NOT
- Do not touch unrelated features or add new dependencies/Gradle/manifest changes without asking.
- Preserve all protections in `docs/PROTECTIONS.md` (no `lockNow()`, emergency `112`/`100` always works, no raw text/URL logging).

## PHASES
1. Baseline / Plan (`/plan-first` if > 3 files).
2. Implement + JVM unit tests (`android-tdd`).
3. Verify (`/run-gates`) + cleanup (`/cleanup`) + `code-reviewer`.

## ACCEPTANCE
- <Measurable metric 1 with numbers>
- <Measurable metric 2 with numbers>

## TESTS AND GATES
- `/run-gates` (canary + `protection_audit.ps1` + `feature_audit.ps1` + `testDebugUnitTest` + `lintDebug`).

## REPORT FORMAT
- Max 12 lines + one before/after table.

## MANUAL STEPS FOR ME
- <Batched numbered list of physical device actions, if any>
