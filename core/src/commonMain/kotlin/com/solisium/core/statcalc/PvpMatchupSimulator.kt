package com.solisium.core.statcalc

/** Attacker vs defender PvP probability lane — never fabricates defender stats. */
object PvpMatchupSimulator {
    fun simulate(
        attackerBuildId: String,
        breakdown: Map<String, StatBreakdown>,
        opponent: OpponentProfile?,
        inputs: CombatInputs,
        ruleset: CombatRulesetSnapshot,
    ): PvpMatchupResult {
        val attackerOnly = inputs.opponentContext == PvpOpponentContext.Unknown || opponent == null
        val profile = opponent ?: OpponentProfile(
            id = "none",
            name = "Unknown",
            isExample = false,
            exampleNote = "",
            stats = emptyMap(),
            profileKind = OpponentProfileKind.UserObserved,
        )
        val probabilities = if (attackerOnly) {
            CombatProbabilityEngine.rawAttackerRatings(breakdown, inputs, ruleset)
        } else {
            CombatProbabilityEngine.evaluate(breakdown, profile, inputs, ruleset)
        }
        return PvpMatchupResult(
            attackerBuildId = attackerBuildId,
            defenderProfileId = if (attackerOnly) null else opponent?.id,
            context = inputs.opponentContext,
            mode = inputs.mode,
            damageType = inputs.damageType,
            rulesetId = ruleset.id,
            probabilities = probabilities,
            attackerOnly = attackerOnly,
        )
    }
}