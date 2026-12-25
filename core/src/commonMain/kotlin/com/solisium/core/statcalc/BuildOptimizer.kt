package com.solisium.core.statcalc

/** Incremental rating exchanges per spec — no overall combat score. */
object BuildOptimizer {
    fun suggestSpecExchanges(
        breakdown: Map<String, StatBreakdown>,
        opponent: OpponentProfile,
        inputs: CombatInputs,
        ruleset: CombatRulesetSnapshot,
        perPoint: List<PerPointBonus>,
        amount: Int = 100,
    ): List<RatingExchangeResult> {
        if (inputs.opponentContext == PvpOpponentContext.Unknown) {
            return listOf(
                RatingExchangeResult(
                    exchangeId = "needs-defender",
                    label = "Defender required",
                    hitChanceBefore = 0.0,
                    hitChanceAfter = 0.0,
                    critChanceBefore = 0.0,
                    critChanceAfter = 0.0,
                    heavyChanceBefore = 0.0,
                    heavyChanceAfter = 0.0,
                    note = "Unknown defender — exchanges need Known defender or Scenario simulation.",
                    estimated = false,
                ),
            )
        }
        val type = inputs.damageType
        val hitOff = BuildAggregator.statValue(breakdown, typed(type, "HitChance")) ?: return emptyList()
        val critOff = BuildAggregator.statValue(breakdown, typed(type, "CriticalHitChance")) ?: return emptyList()
        val heavyOff = BuildAggregator.statValue(breakdown, typed(type, "HeavyAttackChance")) ?: return emptyList()
        val ownEnd = BuildAggregator.statValue(breakdown, typed(type, "Endurance")) ?: 0.0
        val oppCrit = opponentOffense(opponent, type, "CriticalHitChance")
        val eva = opponentDefense(opponent, type, "Evasion")
        val hae = opponentDefense(opponent, type, "HeavyAttackEvasion")
        val hitCap = CombatFormulas.capsFor(inputs.mode, CombatFormulas.PairKind.Hit, ruleset)
        val critCap = CombatFormulas.capsFor(inputs.mode, CombatFormulas.PairKind.Crit, ruleset)
        val heavyCap = CombatFormulas.capsFor(inputs.mode, CombatFormulas.PairKind.Heavy, ruleset)
        val k = ruleset.hitCurveK

        fun chances(hit: Double, crit: Double, heavy: Double) = Triple(
            CombatFormulas.hitChance(hit, eva, hitCap, k),
            CombatFormulas.critChance(crit, opponentDefense(opponent, type, "Endurance"), critCap, k),
            CombatFormulas.heavyAttackChance(heavy, hae, heavyCap, k),
        )

        val before = chances(hitOff, critOff, heavyOff)
        val results = mutableListOf<RatingExchangeResult>()

        fun add(
            id: String,
            label: String,
            after: Triple<Double, Double, Double>,
            note: String,
            estimated: Boolean,
            defense: Pair<Pair<Double, Double>, Pair<Double, Double>>? = null,
        ) {
            results += RatingExchangeResult(
                exchangeId = id,
                label = label,
                hitChanceBefore = before.first,
                hitChanceAfter = after.first,
                critChanceBefore = before.second,
                critChanceAfter = after.second,
                heavyChanceBefore = before.third,
                heavyChanceAfter = after.third,
                opponentCritVsYouBefore = defense?.first?.first,
                opponentCritVsYouAfter = defense?.first?.second,
                glanceVsYouBefore = defense?.second?.first,
                glanceVsYouAfter = defense?.second?.second,
                note = note,
                estimated = estimated,
            )
        }

        add(
            "crit-for-hit",
            "${amount} Crit → ${amount} Hit",
            chances(hitOff + amount, critOff - amount, heavyOff),
            "Reallocate ${amount} critical hit rating to hit rating (same opponent).",
            false,
        )
        add(
            "hit-for-heavy",
            "${amount} Hit → ${amount} Heavy Attack",
            chances(hitOff - amount, critOff, heavyOff + amount),
            "Reallocate ${amount} hit rating to heavy attack rating.",
            false,
        )
        fun defenseVsOpponent(selfEndurance: Double): Pair<Double, Double> {
            val critAgainst = CombatFormulas.critChance(oppCrit, selfEndurance, critCap, k)
            val glance = CombatFormulas.glanceChance(selfEndurance, oppCrit, critCap)
            return critAgainst to glance
        }
        val defBefore = defenseVsOpponent(ownEnd)
        val defAfter = defenseVsOpponent(ownEnd + amount)
        add(
            "offense-for-endurance",
            "${amount} Hit → ${amount} your ${type.name.lowercase()} Endurance",
            chances(hitOff - amount, critOff, heavyOff),
            "You reallocate ${amount} hit rating to ${amount} ${type.name.lowercase()} endurance. " +
                "Opponent crit vs you: ${"%.3f".format(defBefore.first)} → ${"%.3f".format(defAfter.first)}; " +
                "glance: ${"%.3f".format(defBefore.second)} → ${"%.3f".format(defAfter.second)}.",
            false,
            defense = (defBefore.first to defAfter.first) to (defBefore.second to defAfter.second),
        )

        val hitFromDex = perPointRating(perPoint, AttributeId.Dexterity, typed(type, "HitChance"), amount)
        val hitFromStr = perPointRating(perPoint, AttributeId.Strength, typed(type, "HitChance"), amount)
        val critFromDex = perPointRating(perPoint, AttributeId.Dexterity, typed(type, "CriticalHitChance"), amount)
        val critFromStr = perPointRating(perPoint, AttributeId.Strength, typed(type, "CriticalHitChance"), amount)
        val dexStrEstimated = hitFromDex == null || hitFromStr == null || critFromDex == null || critFromStr == null
        add(
            "dex-for-str",
            "${amount} Dexterity → ${amount} Strength (per-point table)",
            chances(
                hitOff - (hitFromDex ?: 0.0) + (hitFromStr ?: 0.0),
                critOff - (critFromDex ?: 0.0) + (critFromStr ?: 0.0),
                heavyOff,
            ),
            if (dexStrEstimated) {
                "Uses configurable per-point table; missing rows — treat mapping as estimated."
            } else {
                "Uses saved per-point bonuses for Dexterity and Strength."
            },
            dexStrEstimated,
        )

        return results
    }

    private fun perPointRating(perPoint: List<PerPointBonus>, attr: AttributeId, statId: String, amount: Int): Double? {
        val row = perPoint.find { it.attribute == attr && it.statId == statId } ?: return null
        return row.perPoint * amount
    }

    private fun typed(type: DamageType, suffix: String): String = when (type) {
        DamageType.Melee -> "melee$suffix"
        DamageType.Ranged -> "ranged$suffix"
        DamageType.Magic -> "magic$suffix"
    }

    private fun opponentOffense(opponent: OpponentProfile, type: DamageType, suffix: String): Double {
        val prefix = when (type) {
            DamageType.Melee -> "melee"
            DamageType.Ranged -> "ranged"
            DamageType.Magic -> "magic"
        }
        return opponent.stats["$prefix$suffix"] ?: 0.0
    }

    private fun opponentDefense(opponent: OpponentProfile, type: DamageType, kind: String): Double {
        val prefix = when (type) {
            DamageType.Melee -> "melee"
            DamageType.Ranged -> "ranged"
            DamageType.Magic -> "magic"
        }
        val key = when (kind) {
            "Evasion" -> "${prefix}Evasion"
            "Endurance" -> "${prefix}Endurance"
            else -> "${prefix}HeavyAttackEvasion"
        }
        return opponent.stats[key] ?: 0.0
    }
}