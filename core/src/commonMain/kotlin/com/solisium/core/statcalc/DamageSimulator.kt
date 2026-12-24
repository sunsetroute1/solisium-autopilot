package com.solisium.core.statcalc

/**
 * Experimental damage rotation simulator — skill formulas remain configurable and labeled.
 */
object DamageSimulator {
    fun defaultSkillStubs(): List<DamageSkillDefinition> = listOf(
        stub("gs-sweep", "Greatsword sweep", "Greatsword", 820.0, 1.15, 2, DamageType.Melee),
        stub("spear-thrust", "Spear thrust", "Spear", 640.0, 1.05, 1, DamageType.Melee),
        stub("bow-volley", "Longbow volley", "Longbow", 520.0, 1.2, 3, DamageType.Ranged),
        stub("staff-bolt", "Staff bolt", "Staff", 480.0, 1.0, 1, DamageType.Magic),
    )

    private fun stub(
        id: String,
        name: String,
        weapon: String,
        base: Double,
        coeff: Double,
        hits: Int,
        type: DamageType,
    ) = DamageSkillDefinition(
        id = id,
        name = name,
        weapon = weapon,
        baseDamage = base,
        coefficient = coeff,
        hitCount = hits,
        damageType = type,
        critEligible = true,
        heavyEligible = true,
        confidence = FormulaStatus.Estimated,
        notes = "Experimental stub — not official skill data.",
    )

    fun simulate(
        breakdown: Map<String, StatBreakdown>,
        inputs: CombatInputs,
        skills: List<DamageSkillDefinition>,
        ruleset: CombatRulesetSnapshot,
    ): DamageSimulationResult {
        val sdbId = "skillDamageBoost"
        val sdb = StatAggregationEngine.statValue(breakdown, sdbId) ?: 0.0
        val sdbPct = CombatFormulas.skillDamageBoostPct(sdb)
        val lines = skills.map { skill ->
            val hitStat = when (skill.damageType) {
                DamageType.Melee -> StatAggregationEngine.statValue(breakdown, "meleeHitChance")
                DamageType.Ranged -> StatAggregationEngine.statValue(breakdown, "rangedHitChance")
                DamageType.Magic -> StatAggregationEngine.statValue(breakdown, "magicHitChance")
            } ?: 0.0
            val perHit = skill.baseDamage * skill.coefficient * (1.0 + sdbPct)
            val expected = perHit * skill.hitCount * (hitStat / 1000.0).coerceIn(0.0, 1.0)
            DamageSimulationLine(
                skillId = skill.id,
                skillName = skill.name,
                expectedDamagePerCast = expected,
                confidence = skill.confidence,
                steps = listOf(
                    "base=${skill.baseDamage} coeff=${skill.coefficient}",
                    "SDB%=${"%.2f".format(sdbPct * 100)}",
                    "hitFactor=${hitStat / 1000.0}",
                    "ruleset=${ruleset.id}",
                ),
            )
        }
        return DamageSimulationResult(
            rulesetId = ruleset.id,
            lines = lines,
            totalExpectedPerRotation = lines.sumOf { it.expectedDamagePerCast },
        )
    }
}