package com.rocybyte.weisome.version

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith

class GenerateVersionTest {
    /** Keeps unprepared local builds visibly distinct from a release. */
    @Test
    fun `local version is marked dev`() {
        assertContains(versionSource("  publishing:\n    version: 0.0.0\n"), "\"0.0.0-dev\"")
    }

    /** Reads the release version rather than the Compose dependency version, including Windows line endings. */
    @Test
    fun `release version comes from publishing`() {
        val yaml = "settings:\r\n  compose:\r\n    version: 1.13.0\r\n  publishing:\r\n    version: 2.4.6\r\n"
        assertContains(versionSource(yaml), "\"2.4.6\"")
    }

    /** Rejects missing or nonnumeric packaging versions instead of displaying a stale value. */
    @Test
    fun `invalid publishing version fails generation`() {
        for (yaml in listOf("", "  publishing:\n    version: wrong\n")) {
            assertFailsWith<IllegalStateException> { versionSource(yaml) }
        }
    }
}
