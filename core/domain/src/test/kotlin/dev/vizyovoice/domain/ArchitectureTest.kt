package dev.vizyovoice.domain

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import org.junit.jupiter.api.Test

/** The domain is the center of the hexagon: it must not know Android, Ktor or any adapter. */
class ArchitectureTest {
    private val domain = Konsist.scopeFromProduction(moduleName = "core/domain")

    @Test
    fun `domain has production files to check`() {
        check(domain.files.isNotEmpty()) { "Konsist found no domain file: the architecture test would be vacuous" }
    }

    @Test
    fun `domain never imports Android, Ktor or an adapter`() {
        domain.imports.assertFalse { import ->
            FORBIDDEN.any { import.name.startsWith(it) }
        }
    }

    private companion object {
        val FORBIDDEN =
            listOf(
                "android.",
                "androidx.",
                "io.ktor.",
                "dev.vizyovoice.adapters",
                "dev.vizyovoice.hub",
                "dev.vizyovoice.remote",
                "org.koin.",
            )
    }
}
