package com.solisium.core.statcalc

import java.nio.file.Files
import java.nio.file.Path

/** JVM import/export — full field round-trip via [StatCalcStore] codecs. */
object CombatDataExchange {
    fun exportBuild(build: CharacterBuild): String = StatCalcStore().exportBuildJson(build)

    fun importBuild(text: String): CharacterBuild? = StatCalcStore().importBuildJson(text)

    fun exportState(state: StatCalcSavedState): String = StatCalcStore().exportStateJson(state)

    fun importState(text: String): StatCalcSavedState? = StatCalcStore().importStateJson(text)

    fun exportStatsCsv(breakdown: Map<String, StatBreakdown>): String =
        StatCalcStore().exportStatsCsv(breakdown)

    fun importStatsCsv(text: String): Map<String, StatBreakdown> =
        StatCalcStore().importStatsCsv(text)

    fun exportDummySessions(sessions: List<DummyTestSession>): String =
        StatCalcStore().exportDummySessionsJson(sessions)

    fun importDummySessions(text: String): List<DummyTestSession> =
        StatCalcStore().importDummySessionsJson(text)

    fun exportPvpObservations(sessions: List<PvpObservationSession>): String =
        StatCalcStore().exportPvpObservationsJson(sessions)

    fun importPvpObservations(text: String): List<PvpObservationSession> =
        StatCalcStore().importPvpObservationsJson(text)

    fun writeText(path: Path, text: String) = Files.writeString(path, text)

    fun readText(path: Path): String = Files.readString(path)
}