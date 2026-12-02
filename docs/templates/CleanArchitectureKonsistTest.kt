package com.focusguard.app.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.architecture.KoArchitectureCreator.assertArchitecture
import com.lemonappdev.konsist.api.architecture.Layer
import com.lemonappdev.konsist.api.ext.list.withNameEndingWith
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Test

/**
 * Drop-in Konsist architecture tests for FocusGuard (`com.focusguard.app`).
 * Setup:
 * 1. Add `testImplementation("com.lemonappdev:konsist:<latest-version>")` in `app/build.gradle.kts` (after asking user approval per AGENTS.md).
 * 2. Copy this file to `app/src/test/java/com/focusguard/app/architecture/CleanArchitectureKonsistTest.kt`.
 */
class CleanArchitectureKonsistTest {

    @Test
    fun `clean architecture layers respect dependency direction`() {
        Konsist
            .scopeFromProduction()
            .assertArchitecture {
                val domain = Layer("Domain", "com.focusguard.app..domain..")
                val presentation = Layer("Presentation", "com.focusguard.app..ui..")
                val data = Layer("Data", "com.focusguard.app..data..")

                domain.dependsOnNothing()
                presentation.dependsOn(domain)
                data.dependsOn(domain)
            }
    }

    @Test
    fun `domain layer stays pure kotlin without android or compose imports`() {
        Konsist
            .scopeFromPackage("com.focusguard.app.domain..")
            .files
            .assertTrue { file ->
                file.imports.none { imp ->
                    imp.name.startsWith("android.") ||
                        imp.name.startsWith("androidx.") ||
                        imp.name.startsWith("dagger.")
                }
            }
    }

    @Test
    fun `use cases reside in domain usecase package`() {
        Konsist
            .scopeFromProduction()
            .classes()
            .withNameEndingWith("UseCase")
            .assertTrue { it.resideInPackage("..domain..usecase..") }
    }

    @Test
    fun `view models reside in feature or ui package`() {
        Konsist
            .scopeFromProduction()
            .classes()
            .withNameEndingWith("ViewModel")
            .assertTrue {
                it.resideInPackage("..feature..") || it.resideInPackage("..ui..")
            }
    }

    @Test
    fun `domain files do not call system time directly`() {
        Konsist
            .scopeFromPackage("com.focusguard.app.domain..")
            .files
            .assertTrue { file ->
                !file.text.contains("System.currentTimeMillis(") &&
                    !file.text.contains("SystemClock.")
            }
    }
}
