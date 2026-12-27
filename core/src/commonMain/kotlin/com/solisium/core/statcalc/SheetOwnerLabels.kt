package com.solisium.core.statcalc

/** Neutral sheet labels — never embed a real person's name in presets. */
object SheetOwnerLabels {
    const val PREDATOR_EXAMPLE_BUILD_ID = "predator-example-sheet"
    const val LEGACY_PREDATOR_BUILD_ID = "predator-morgan"

    fun neutralSheetLabel(): String = "Your sheet"

    fun predatorBuildName(ownerName: String?): String {
        val trimmed = ownerName?.trim()?.takeIf { it.isNotEmpty() }
        return if (trimmed == null) {
            "Predator — ${neutralSheetLabel()}"
        } else {
            "Predator — $trimmed's sheet"
        }
    }

    fun predatorExampleNote(ownerName: String?): String {
        val whose = ownerName?.trim()?.takeIf { it.isNotEmpty() }?.let { "$it's " } ?: ""
        return "Example totals from ${whose}Dec 2026 Predator sheet import. Values are final sheet totals, " +
            "not a per-item breakdown. Ranged Heavy Attack Chance 880 and Ranged Heavy Attack Evasion 565 " +
            "were player-confirmed on the source sheet."
    }

    fun applyPredatorExampleLabels(build: CharacterBuild, ownerName: String?): CharacterBuild {
        if (build.preset != BuildPreset.Predator || !build.isExample) return build
        val id = when (build.id) {
            LEGACY_PREDATOR_BUILD_ID, PREDATOR_EXAMPLE_BUILD_ID -> PREDATOR_EXAMPLE_BUILD_ID
            else -> build.id
        }
        return build.copy(
            id = id,
            name = predatorBuildName(ownerName),
            exampleNote = predatorExampleNote(ownerName),
        )
    }

    fun migrateState(state: StatCalcSavedState, ownerName: String?): StatCalcSavedState {
        val builds = state.builds.map { applyPredatorExampleLabels(it, ownerName) }
        val activeBuildId = when (state.activeBuildId) {
            LEGACY_PREDATOR_BUILD_ID -> PREDATOR_EXAMPLE_BUILD_ID
            else -> state.activeBuildId
        }
        val compareBuildId = when (state.compareBuildId) {
            LEGACY_PREDATOR_BUILD_ID -> PREDATOR_EXAMPLE_BUILD_ID
            else -> state.compareBuildId
        }
        return state.copy(builds = builds, activeBuildId = activeBuildId, compareBuildId = compareBuildId)
    }
}