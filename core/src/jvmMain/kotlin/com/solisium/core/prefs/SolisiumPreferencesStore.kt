package com.solisium.core.prefs

import com.solisium.core.json.JsonParser
import com.solisium.core.json.JsonValue
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

data class SolisiumPreferences(
    val sheetOwnerName: String = "",
)

/** App-wide UI preferences under ~/.solisium/preferences.json */
class SolisiumPreferencesStore(
    private val home: Path = Path.of(System.getProperty("user.home"), ".solisium"),
) {
    fun path(): Path = home.resolve("preferences.json")

    fun load(): SolisiumPreferences {
        val file = path()
        if (!Files.isRegularFile(file)) return SolisiumPreferences()
        return runCatching {
            val root = JsonParser.parse(Files.readString(file, StandardCharsets.UTF_8)).asObj()
            SolisiumPreferences(sheetOwnerName = root.str("sheetOwnerName") ?: "")
        }.getOrDefault(SolisiumPreferences())
    }

    fun save(prefs: SolisiumPreferences) {
        Files.createDirectories(home)
        fun q(text: String): String = buildString {
            append('"')
            text.forEach { ch ->
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
            append('"')
        }
        val body = "{\n  \"sheetOwnerName\": ${q(prefs.sheetOwnerName)}\n}\n"
        Files.writeString(path(), body, StandardCharsets.UTF_8)
    }
}