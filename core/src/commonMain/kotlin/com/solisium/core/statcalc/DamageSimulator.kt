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
        damageConfig: DamageSimulationConfig = DamageSimulationConfig(),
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
                        "baseDamage=${skill.baseDamage} coeff=${skill.coefficient} hits=${skill.hitCount} type=${skill.damageType}",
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
        val multipliers = DamageBonusResolver.resolve(
            breakdown,
            opponent,
            damageConfig,
            defenderKnown = true,
        )

        val lines = skills.filter { it.damageType == inputs.damageType }.map { skill ->
            val perHit = skill.baseDamage * skill.coefficient * (1.0 + sdbPct)
            val expected = CombatFormulas.expectedDamagePerCast(
                perHit,
                skill.hitCount,
                hitP,
                critP,
                heavyP,
                skill.critEligible,
                skill.heavyEligible,
                multipliers.critDamage,
                multipliers.heavyDamage,
            )
            val multNotes = buildList {
                add("hitP=$hitP (formula hit-vs-evasion, ruleset ${ruleset.id})")
                add("critP=$critP heavyP=$heavyP")
                if (skill.critEligible) {
                    val m = multipliers.critDamage
                    add(
                        if (m != null) {
                            "critDamageMult=$m (sheet/override %, formula critical-damage-multiplier)"
                        } else {
                            "critDamageMult=1.0 (experimental — no sourced crit damage inputs)"
                        },
                    )
                }
                if (skill.heavyEligible) {
                    val m = multipliers.heavyDamage
                    add(
                        if (m != null) {
                            "heavyDamageMult=$m (sheet/override %, formula heavy-damage-multiplier)"
                        } else {
                            "heavyDamageMult=1.0 (experimental — no sourced heavy damage inputs)"
                        },
                    )
                }
                add("SDB%=${sdbPct * 100} (denom ${ruleset.sdbDenominator})")
                add("perHit=$perHit × hits=${skill.hitCount}")
                addAll(multipliers.notes)
                add("output confidence: experimental")
            }
            DamageSimulationLine(
                skillId = skill.id,
                skillName = skill.name,
                expectedDamagePerCast = expected,
                confidence = FormulaStatus.Estimated,
                steps = multNotes,
            )
        }
        return DamageSimulationResult(
            rulesetId = ruleset.id,
            lines = lines,
            totalExpectedPerRotation = lines.sumOf { it.expectedDamagePerCast ?: 0.0 },
        )
    }
}