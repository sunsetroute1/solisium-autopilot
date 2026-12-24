package com.solisium.core.statcalc

/** Incremental stat exchanges — no overall combat score. */
object BuildOptimizer {
    fun suggestAttributeIncrements(
        breakdown: Map<String, StatBreakdown>,
        opponent: OpponentProfile,
        inputs: CombatInputs,
        ruleset: CombatRulesetSnapshot,
        increments: List<Int>,
    ): List<StatExchangeSuggestion> {
        if (inputs.opponentContext == PvpOpponentContext.Unknown) {
            return listOf(
                StatExchangeSuggestion(
                    attribute = AttributeId.Strength,
                    increment = 0,
                    meleeHitDelta = 0.0,
                    meleeCritDelta = 0.0,
                    note = "Defender unknown — optimizer needs Known defender or Scenario simulation.",
                ),
            )
        }
        val hitCap = CombatFormulas.capsFor(inputs.mode, CombatFormulas.PairKind.Hit, ruleset)
        val critCap = CombatFormulas.capsFor(inputs.mode, CombatFormulas.PairKind.Crit, ruleset)
        val hitOff = BuildAggregator.statValue(breakdown, "meleeHitChance") ?: return emptyList()
        val critOff = BuildAggregator.statValue(breakdown, "meleeCriticalHitChance") ?: return emptyList()
        val eva = opponent.stats["meleeEvasion"] ?: return emptyList()
        val end = opponent.stats["meleeEndurance"] ?: return emptyList()
        return increments.flatMap { step ->
            AttributeId.entries.map { attr ->
                val bonus = perPointBonusFor(attr)
                val ratingBump = bonus * step
                val hitDelta = CombatFormulas.hitChance(hitOff + ratingBump, eva, hitCap) -
                    CombatFormulas.hitChance(hitOff, eva, hitCap)
                val critDelta = CombatFormulas.critChance(critOff + ratingBump, end, critCap) -
                    CombatFormulas.critChance(critOff, end, critCap)
                StatExchangeSuggestion(
                    attribute = attr,
                    increment = step,
                    meleeHitDelta = hitDelta,
                    meleeCritDelta = critDelta,
                    note = "Δ if +$step ${attr.name} adds ~$ratingBump melee hit/crit rating (estimated mapping).",
                )
            }
        }
    }

    private fun perPointBonusFor(attribute: AttributeId): Double = when (attribute) {
        AttributeId.Strength, AttributeId.Dexterity -> 2.0
        AttributeId.Perception -> 1.5
        else -> 1.0
    }
}