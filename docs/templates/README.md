# Templates (Drop-in Deterministic Guardrails)

Copy these into your main FocusGuard Android repo to enforce `AGENTS.md` rules at compile/test time instead of relying only on AI memory:

1. **`CleanArchitectureKonsistTest.kt`** -> copy into `app/src/test/...` (or `:core:domain` / dedicated test module), add `com.lemonappdev:konsist`, and update `com.focusguard` to your exact package prefix.
2. **`detekt-focusguard.yml`** -> copy into `config/detekt/detekt.yml`, apply the `io.gitlab.arturbosch.detekt` plugin with `buildUponDefaultConfig = true`, and add `detekt` + `ktlintCheck` (and optionally `io.nlopez.compose.rules:detekt`) to `/run-gates`.
