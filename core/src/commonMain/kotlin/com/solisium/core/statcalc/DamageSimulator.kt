package com.solisium.core.statcalc

/**
 * Experimental damage rotation simulator — user-configured skill parameters only.
 * Uses [CombatProbabilityEngine] for hit/crit/heavy when defender is known.
 */
object DamageSimulator {
    fun simulate(
        breakdown: Map<String, StatBreakdown>,
        opponent: OpponentProfile,
        inputs: CombatInputs,
        skills: List<DamageSkillDefinition>,
        ruleset: CombatRulesetSnapshot,
    ): DamageSimulationResult {
        if (inputs.opponentContext == PvpOpponentContext.Unknown) {
            val lines = skills.map { skill ->
                DamageSimulationLine(
                    skillId = skill.id,
                    skillName = skill.name,
                    expectedDamagePerCast = null,
                    confidence = skill.confidence,
                    steps = listOf(
                        "weapon=${skill.weapon}",
                        "baseDamage=${skill.baseDamage} coeff=${skill.coefficient} hits=${skill.hitCount}",
                        "experimental user parameters — no expected damage without defender",
                        "ruleset=${ruleset.id}",
                    ),
                    rawInputsOnly = true,
                )
            }
            return DamageSimulationResult(
                rulesetId = ruleset.id,
                lines = lines,
                totalExpectedPerRotation = null,
                defenderRequired = true,
            )
        }

        val probs = CombatProbabilityEngine.evaluate(breakdown, opponent, inputs, ruleset)
        val hitP = probs.find { it.id == "hit" }?.chance ?: 0.0
        val critP = probs.find { it.id == "crit" }?.chance ?: 0.0
        val heavyP = probs.find { it.id == "heavy" }?.chance ?: 0.0
        val sdb = StatAggregationEngine.statValue(breakdown, "skillDamageBoost") ?: 0.0
        val sdbPct = CombatFormulas.skillDamageBoostPct(sdb, ruleset.sdbDenominator)

        val lines = skills.filter { it.damageType == inputs.damageType }.map { skill ->
            val perHit = skill.baseDamage * skill.coefficient * (1.0 + sdbPct)
            val critMult = if (skill.critEligible) 1.0 + critP else 1.0
            val heavyMult = if (skill.heavyEligible) 1.0 + heavyP * 0.5 else 1.0
            val expected = perHit * skill.hitCount * hitP * critMult * heavyMult
            DamageSimulationLine(
                skillId = skill.id,
                skillName = skill.name,
                expectedDamagePerCast = expected,
                confidence = skill.confidence,
                steps = listOf(
                    "hitP=$hitP (formula hit-vs-evasion, ruleset ${ruleset.id})",
                    "critP=$critP heavyP=$heavyP",
                    "SDB%=${sdbPct * 100} (denom ${ruleset.sdbDenominator})",
                    "perHit=$perHit × hits=${skill.hitCount}",
                ),
            )
        }
        return DamageSimulationResult(
            rulesetId = ruleset.id,
            lines = lines,
            totalExpectedPerRotation = lines.sumOf { it.expectedDamagePerCast ?: 0.0 },
        )
    }
}