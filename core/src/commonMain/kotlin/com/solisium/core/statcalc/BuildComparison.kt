package com.solisium.core.statcalc

object BuildComparer {
    private val compareStats = listOf(
        "meleeHitChance" to "Melee Hit Chance",
        "rangedHitChance" to "Ranged Hit Chance",
        "magicHitChance" to "Magic Hit Chance",
        "meleeCriticalHitChance" to "Melee Critical Hit Chance",
        "rangedCriticalHitChance" to "Ranged Critical Hit Chance",
        "magicCriticalHitChance" to "Magic Critical Hit Chance",
        "meleeHeavyAttackChance" to "Melee Heavy Attack Chance",
        "rangedHeavyAttackChance" to "Ranged Heavy Attack Chance",
        "magicHeavyAttackChance" to "Magic Heavy Attack Chance",
        "meleeEvasion" to "Melee Evasion",
        "rangedEvasion" to "Ranged Evasion",
        "magicEvasion" to "Magic Evasion",
        "meleeEndurance" to "Melee Endurance",
        "rangedEndurance" to "Ranged Endurance",
        "magicEndurance" to "Magic Endurance",
        "meleeHeavyAttackEvasion" to "Melee Heavy Attack Evasion",
        "rangedHeavyAttackEvasion" to "Ranged Heavy Attack Evasion",
        "magicHeavyAttackEvasion" to "Magic Heavy Attack Evasion",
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
        dummySessions: List<DummyTestSession> = emptyList(),
        ruleset: CombatRulesetSnapshot = CombatRulesetRegistry.defaultRuleset(),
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

        val equipmentSourceDeltas = equipmentContributionDeltas(leftBreak, rightBreak)

        val leftCombat = if (inputs.opponentContext == PvpOpponentContext.Unknown) {
            CombatEvaluator.rawAttackerRatings(leftBreak, inputs, ruleset)
        } else {
            CombatEvaluator.evaluateCombat(leftBreak, opponent, inputs, ruleset)
        }
        val rightCombat = if (inputs.opponentContext == PvpOpponentContext.Unknown) {
            CombatEvaluator.rawAttackerRatings(rightBreak, inputs, ruleset)
        } else {
            CombatEvaluator.evaluateCombat(rightBreak, opponent, inputs, ruleset)
        }
        val implications = explainImplications(left, right, leftBreak, rightBreak, leftCombat, rightCombat)
        val survivability = survivabilityNotes(leftBreak, rightBreak)
        val dummyNotes = dummyComparisonNotes(left, right, dummySessions)
        return BuildComparison(
            attributes,
            stats,
            equipmentSourceDeltas,
            leftCombat,
            rightCombat,
            implications,
            survivability,
            dummyNotes,
        )
    }

    private fun equipmentContributionDeltas(
        leftBreak: Map<String, StatBreakdown>,
        rightBreak: Map<String, StatBreakdown>,
    ): List<CompareRow> {
        val gearSources = setOf("weapon", "armor", "accessory", "traits", "passives", "buffs", "conditional", "attributes")
        return compareStats.mapNotNull { (statId, label) ->
            val lGear = sumSources(leftBreak[statId], gearSources)
            val rGear = sumSources(rightBreak[statId], gearSources)
            if (lGear == null && rGear == null) null
            else CompareRow(statId, "$label (equipment sources)", lGear, rGear, delta(lGear, rGear))
        }
    }

    private fun sumSources(row: StatBreakdown?, sources: Set<String>): Double? {
        if (row == null || row.unknown) return null
        val matched = row.contributions.filter { it.source in sources }
        if (matched.isEmpty()) return 0.0
        return matched.sumOf { it.value }
    }

    private fun delta(l: Double?, r: Double?): Double? = if (l == null || r == null) null else r - l

    private fun survivabilityNotes(
        leftBreak: Map<String, StatBreakdown>,
        rightBreak: Map<String, StatBreakdown>,
    ): List<String> {
        val lines = mutableListOf<String>()
        val pairs = listOf(
            "maxHealth" to "Max Health",
            "damageReduction" to "Damage Reduction",
            "meleeEvasion" to "Melee Evasion",
            "rangedEvasion" to "Ranged Evasion",
            "magicEvasion" to "Magic Evasion",
            "meleeEndurance" to "Melee Endurance",
            "rangedEndurance" to "Ranged Endurance",
            "magicEndurance" to "Magic Endurance",
            "meleeHeavyAttackEvasion" to "Melee HAE",
            "rangedHeavyAttackEvasion" to "Ranged HAE",
            "magicHeavyAttackEvasion" to "Magic HAE",
            "stunResistance" to "Stun Resistance",
            "collisionResistance" to "Collision Resistance",
        )
        pairs.forEach { (id, label) ->
            val l = BuildAggregator.statValue(leftBreak, id)
            val r = BuildAggregator.statValue(rightBreak, id)
            if (l != null && r != null && l != r) {
                lines += "$label: ${fmt(l)} → ${fmt(r)} (${sign(r - l)})."
            }
        }
        val lDr = BuildAggregator.statValue(leftBreak, "damageReduction")
        val rDr = BuildAggregator.statValue(rightBreak, "damageReduction")
        if (lDr != null && rDr != null && lDr != rDr) {
            lines += "Higher Damage Reduction subtracts more from each on-hit packet — strongest vs multi-hit skills."
        }
        return lines
    }

    private fun dummyComparisonNotes(
        left: CharacterBuild,
        right: CharacterBuild,
        sessions: List<DummyTestSession>,
    ): List<String> {
        val leftS = sessions.filter { it.buildId == left.id }.maxByOrNull { it.durationSec }
        val rightS = sessions.filter { it.buildId == right.id }.maxByOrNull { it.durationSec }
        if (leftS == null && rightS == null) {
            return listOf("No dummy test sessions saved for either build. Record sessions on the Dummy testing tab to compare measured DPS.")
        }
        val lines = mutableListOf<String>()
        if (leftS != null) {
            val m = DummyTesting.analyze(leftS)
            lines += "${left.name} dummy (${leftS.dummyType.label}): DPS ${m.dps?.let { "%.0f".format(it) } ?: "—"}, crit ${pct(m.critFrequency)}."
        }
        if (rightS != null) {
            val m = DummyTesting.analyze(rightS)
            lines += "${right.name} dummy (${rightS.dummyType.label}): DPS ${m.dps?.let { "%.0f".format(it) } ?: "—"}, crit ${pct(m.critFrequency)}."
        }
        lines += "Dummy results are measured training performance — not used in PvP probability formulas."
        return lines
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
            lines += "${right.name} $word ${"%.2f".format(kotlin.math.abs(delta) * 100)} percentage points of Hit Chance versus ${left.name} under the same defender context."
        }
        if (leftCrit?.chance != null && rightCrit?.chance != null) {
            lines += "Critical Hit chance changes by ${"%.2f".format((rightCrit.chance - leftCrit.chance) * 100)} points."
        }
        if (leftHeavy?.unknown == true || rightHeavy?.unknown == true) {
            lines += "Heavy Attack comparison is incomplete because at least one Heavy Attack or Heavy Attack Evasion value is unknown."
        } else if (leftHeavy?.chance != null && rightHeavy?.chance != null) {
            lines += "Heavy Attack chance changes by ${"%.2f".format((rightHeavy.chance - leftHeavy.chance) * 100)} points (after Hit)."
        }

        val leftSdb = BuildAggregator.statValue(leftBreak, "skillDamageBoost")
        val rightSdb = BuildAggregator.statValue(rightBreak, "skillDamageBoost")
        if (leftSdb != null && rightSdb != null) {
            lines += "Skill Damage Boost multiplier: ${"%.2f".format(CombatFormulas.skillDamageBoostPct(leftSdb) * 100)}% → ${"%.2f".format(CombatFormulas.skillDamageBoostPct(rightSdb) * 100)}% (community curve)."
        }

        if (left.aggregationMode == AggregationMode.Sheet || right.aggregationMode == AggregationMode.Sheet) {
            lines += "Sheet-import builds use final totals; equipment source rows are empty unless you switch to equipment aggregation."
        }
        BuildAggregator.aggregationWarnings(left).forEach { lines += "Left build: $it" }
        BuildAggregator.aggregationWarnings(right).forEach { lines += "Right build: $it" }
        return lines
    }

    private fun fmt(v: Double): String =
        if (v == v.toLong().toDouble()) v.toLong().toString() else "%.1f".format(v)

    private fun sign(delta: Double): String =
        when {
            delta > 0 -> "+${fmt(delta)}"
            delta < 0 -> fmt(delta)
            else -> "0"
        }

    private fun pct(v: Double?): String = when (v) {
        null -> "—"
        else -> "${"%.1f".format(v * 100)}%"
    }
}