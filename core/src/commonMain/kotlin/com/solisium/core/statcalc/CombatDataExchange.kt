package com.solisium.core.statcalc

/** Import/export helpers — string based for multiplatform; desktop writes files. */
object CombatDataExchange {
    fun exportBuildJson(build: CharacterBuild): String = buildJson(build)

    fun exportStatsCsv(breakdown: Map<String, StatBreakdown>): String {
        val header = "statId,total,unknown"
        val rows = breakdown.values.sortedBy { it.statId }.map { row ->
            "${row.statId},${row.total ?: ""},${row.unknown}"
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    fun exportDummySessionsJson(sessions: List<DummyTestSession>): String =
        sessions.joinToString(prefix = "[", postfix = "]") { encodeDummy(it) }

    fun exportPvpObservationsJson(sessions: List<PvpObservationSession>): String =
        sessions.joinToString(prefix = "[", postfix = "]") { encodePvp(it) }

    private fun buildJson(build: CharacterBuild): String = buildString {
        append("{")
        append("\"id\":\"").append(build.id).append("\",")
        append("\"name\":\"").append(escape(build.name)).append("\",")
        append("\"preset\":\"").append(build.preset.name).append("\",")
        append("\"aggregationMode\":\"").append(build.aggregationMode.name).append("\"")
        append("}")
    }

    private fun encodeDummy(s: DummyTestSession): String = buildString {
        append("{")
        append("\"id\":\"").append(s.id).append("\",")
        append("\"buildId\":\"").append(s.buildId).append("\",")
        append("\"totalDamage\":").append(s.totalDamage)
        append("}")
    }

    private fun encodePvp(s: PvpObservationSession): String = buildString {
        append("{")
        append("\"id\":\"").append(s.id).append("\",")
        append("\"attempts\":").append(s.attempts).append(",")
        append("\"hits\":").append(s.hits)
        append("}")
    }

    private fun escape(text: String): String = text.replace("\\", "\\\\").replace("\"", "\\\"")
}