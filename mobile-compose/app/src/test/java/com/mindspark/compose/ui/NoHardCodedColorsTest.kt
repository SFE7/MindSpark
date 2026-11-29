package com.mindspark.compose.ui

import org.junit.Assert.fail
import org.junit.Test
import java.io.File

class NoHardCodedColorsTest {

    @Test
    fun noHardCodedColorsOutsideAllowedFiles() {
        val mainJavaDir = listOf(
            File("app/src/main/java"),
            File("src/main/java")
        ).firstOrNull { it.exists() }
            ?: error("Could not locate src/main/java from ${File(".").absolutePath}")

        val allowedSuffixes = listOf(
            "ui/theme/Color.kt",
            "ui/theme/MsColors.kt",
            "features/whiteboard/logic/Palette.kt"
        )

        val pattern = Regex("""Color\(0x[0-9A-Fa-f]+|#[0-9A-Fa-f]{6}""")
        val offenders = mutableListOf<String>()

        mainJavaDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val normalized = file.invariantSeparatorsPath
                if (allowedSuffixes.any { normalized.endsWith(it) }) return@forEach

                file.readLines().forEachIndexed { idx, line ->
                    val trimmed = line.trim()
                    if (trimmed.startsWith("//") || trimmed.startsWith("*")) return@forEachIndexed
                    if (pattern.containsMatchIn(line)) {
                        offenders.add("$normalized:${idx + 1}: $trimmed")
                    }
                }
            }

        if (offenders.isNotEmpty()) {
            fail("Hard-coded colors found outside allowed files:\n" + offenders.joinToString("\n"))
        }
    }
}
