package com.solisium.core.statcalc

object BuildComparer {
    private val compareStats = listOf(
        "meleeHitChance" to "Melee Hit Chance",
        "rangedHitChance" to "Ranged Hit Chance",
        "magicHitChance" to "Magic Hit Chance",
        "meleeCriticalHitChance" to "Melee Critical Hit Chance",
        "meleeHeavyAttackChance" to "Melee Heavy Attack Chance",
        "rangedHeavyAttackChance" to "Ranged Heavy Attack Chance",
        "magicHeavyAttackChance" to "Magic Heavy Attack Chance",
        "meleeEvasion" to "Melee Evasion",
        "meleeEndurance" to "Melee Endurance",
        "meleeHeavyAttackEvasion" to "Melee Heavy Attack Evasion",
        "stunChance" to "Stun Chance",
        "stunResistance" to "Stun Resistance",
        "collisionChance" to "Collision Chance",
        "collisionResistance" to "Collision Resistance",
        "skillDamageBoost" to "Skill Damage Boost",
        "bonusDamage" to "Bonus Damage",
        "damageReduction" to "Damage Reduction",
        "maxHealth" to "Max Health",
        "cooldownSpeed" to "Cooldown Speed",
        "attackSpeedPct" to "Attack Speed %",
    )

    fun compareBuilds(
        left: CharacterBuild,
        right: CharacterBuild,
        leftBreak: Map<String, StatBreakdown>,
        rightBreak: Map<String, StatBreakdown>,
        opponent: OpponentProfile,
        inputs: CombatInputs,
    ): BuildComparison {
        val attributes = AttributeId.entries.map { id ->
            val l = left.attributes[id] ?: 0
            val r = right.attributes[id] ?: 0
            CompareRow(id.name.lowercase(), id.name.lowercase(), l.toDouble(), r.toDouble(), (r - l).toDouble())
        }

        val stats = compareStats.map { (statId, label) ->
            val l = BuildAggregator.statValue(leftBreak, statId)
            val r = BuildAggregator.statValue(rightBreak, statId)
            CompareRow(statId, label, l, r, if (l == null || r == null) null else r - l)
        }

        val leftCombat = CombatEvaluator.evaluateCombat(leftBreak, opponent, inputs)
        val rightCombat = CombatEvaluator.evaluateCombat(rightBreak, opponent, inputs)
        val implications = explainImplications(left, right, leftBreak, rightBreak, leftCombat, rightCombat)
        return BuildComparison(attributes, stats, leftCombat, rightCombat, implications)
    }

    private fun explainImplications(
        left: CharacterBuild,
        right: CharacterBuild,
        leftBreak: Map<String, StatBreakdown>,
        rightBreak: Map<String, StatBreakdown>,
        leftCombat: List<ProbabilityResult>,
        rightCombat: List<ProbabilityResult>,
    ): List<String> {
        val lines = mutableListOf<String>()
        val leftHit = leftCombat.find { it.id == "hit" }
        val rightHit = rightCombat.find { it.id == "hit" }
        val leftCrit = leftCombat.find { it.id == "crit" }
        val rightCrit = rightCombat.find { it.id == "crit" }
        val leftHeavy = leftCombat.find { it.id == "heavy" }
        val rightHeavy = rightCombat.find { it.id == "heavy" }

        if (leftHit?.chance != null && rightHit?.chance != null) {
            val delta = rightHit.chance - leftHit.chance
            val word = if (delta >= 0) "gains" else "loses"
            lines += "${right.name} $word ${"%.2f".format(kotlin.math.abs(delta) * 100)} percentage points of Hit Chance versus ${left.name} against the same opponent."
        }
        if (leftCrit?.chance != null && rightCrit?.chance != null) {
            val delta = rightCrit.chance - leftCrit.chance
            lines += "Critical Hit chance changes by ${"%.2f".format(delta * 100)} points. Crit uses max Base Damage; Endurance on the opponent still gates this separately from Hit."
        }
        if (leftHeavy?.unknown == true || rightHeavy?.unknown == true) {
            lines += "Heavy Attack comparison is incomplete because at least one Heavy Attack or Heavy Attack Evasion value is unknown."
        } else if (leftHeavy?.chance != null && rightHeavy?.chance != null) {
            lines += "Heavy Attack chance changes by ${"%.2f".format((rightHeavy.chance - leftHeavy.chance) * 100)} points. Heavy Attack still requires a successful Hit first."
        }

        val leftSdb = BuildAggregator.statValue(leftBreak, "skillDamageBoost")
        val rightSdb = BuildAggregator.statValue(rightBreak, "skillDamageBoost")
        if (leftSdb != null && rightSdb != null) {
            lines += "Skill Damage Boost multiplier moves from ${"%.2f".format(CombatFormulas.skillDamageBoostPct(leftSdb) * 100)}% to ${"%.2f".format(CombatFormulas.skillDamageBoostPct(rightSdb) * 100)}% using the community SDB curve."
        }

        val leftDr = BuildAggregator.statValue(leftBreak, "damageReduction")
        val rightDr = BuildAggregator.statValue(rightBreak, "damageReduction")
        if (leftDr != null && rightDr != null && leftDr != rightDr) {
            lines += "Damage Reduction changes by ${rightDr - leftDr}. This is a flat on-hit subtraction, strongest against multi-hit skills."
        }

        if (left.aggregationMode == AggregationMode.Sheet || right.aggregationMode == AggregationMode.Sheet) {
            lines += "At least one build uses imported sheet totals. Equipment source rows are empty unless you enter items yourself."
        }
        return lines
    }
}