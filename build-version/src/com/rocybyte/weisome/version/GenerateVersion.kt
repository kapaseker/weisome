package com.rocybyte.weisome.version

import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.readText
import kotlin.io.path.writeText
import org.jetbrains.amper.plugins.Input
import org.jetbrains.amper.plugins.Output
import org.jetbrains.amper.plugins.TaskAction

/** Generates the same compile-time version for desktop and browser UI from the packaging version. */
@TaskAction
fun generateVersion(@Input moduleFile: Path, @Output outputDirectory: Path) {
    val source = versionSource(moduleFile.readText(Charsets.UTF_8))
    outputDirectory.createDirectories()
    val output = outputDirectory.resolve("AppVersion.kt")
    output.writeText(source, Charsets.UTF_8)
}

/** Converts the publishing version into common Kotlin source, marking the reserved local version as dev. */
internal fun versionSource(moduleYaml: String): String {
    val publishing = moduleYaml.substringAfter("  publishing:", missingDelimiterValue = "")
    val version = Regex("(?m)^    version: ([0-9]+\\.[0-9]+\\.[0-9]+)[ \\t]*\\r?$")
        .find(publishing)?.groupValues?.get(1) ?: error("Missing numeric publishing.version")
    val displayVersion = if (version == "0.0.0") "0.0.0-dev" else version
    return """
        package com.rocybyte.weisome.generated

        /** App version generated from the build's publishing version. */
        const val AppVersion: String = "$displayVersion"

    """.trimIndent()
}
