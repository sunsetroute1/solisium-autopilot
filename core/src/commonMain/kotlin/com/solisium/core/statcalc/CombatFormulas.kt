package com.solisium.core.statcalc

object CombatFormulas {
    const val CURVE_K = 1000.0
    const val CC_CURVE_K = 250.0
    const val ATTRIBUTE_CAP = 130

    fun clamp(value: Double, min: Double, max: Double): Double =
        minOf(max, maxOf(min, value))

    fun clampGap(gap: Double, cap: GapCap?): Double {
        if (cap == null) return gap
        return clamp(gap, cap.min, cap.max)
    }

    fun curveAdvantage(advantage: Double, k: Double): Double {
        if (advantage <= 0) return 0.0
        return advantage / (advantage + k)
    }

    fun evasionChance(evasion: Double, hit: Double, cap: GapCap? = null, k: Double = CURVE_K): Double {
        val gap = clampGap(hit - evasion, cap)
        if (gap >= 0) return 0.0
        return curveAdvantage(-gap, k)
    }

    fun hitChance(hit: Double, evasion: Double, cap: GapCap? = null, k: Double = CURVE_K): Double =
        1.0 - evasionChance(evasion, hit, cap, k)

    fun critChance(crit: Double, endurance: Double, cap: GapCap? = null, k: Double = CURVE_K): Double {
        val gap = clampGap(crit - endurance, cap)
        if (gap <= 0) return 0.0
        return curveAdvantage(gap, k)
    }

    fun glanceChance(endurance: Double, crit: Double, cap: GapCap? = null): Double {
        val gap = clampGap(crit - endurance, cap)
        if (gap >= 0) return 0.0
        return curveAdvantage(-gap, CURVE_K)
    }

    fun heavyAttackChance(heavy: Double, heavyEvasion: Double, cap: GapCap? = null, k: Double = CURVE_K): Double {
        val gap = clampGap(heavy - heavyEvasion, cap)
        if (gap <= 0) return 0.0
        return curveAdvantage(gap, k)
    }

    fun ccLandChance(
        chance: Double,
        resistance: Double,
        baseChance: Double,
        cap: GapCap? = null,
        ccK: Double = CC_CURVE_K,
    ): Double {
        val base = clamp(baseChance, 0.0, 1.0)
        val gap = clampGap(chance - resistance, cap)
        if (gap == 0.0) return base
        if (gap < 0) {
            val x = -gap
            return base * (ccK / (ccK + x))
        }
        return 1.0 - (1.0 - base) * (ccK / (ccK + gap))
    }

    fun skillDamageBoostPct(sdb: Double, denominator: Double = 1000.0): Double {
        if (sdb <= 0) return 0.0
        return sdb / (sdb + denominator)
    }

    /** Critical damage dealt/resist are percentage-point sheet stats (community/datamined interaction). */
    fun criticalDamageMultiplier(dealtPct: Double, resistPct: Double): Double {
        val delta = maxOf(0.0, dealtPct - resistPct)
        return 1.0 + delta / 100.0
    }

    /** Heavy bonus/resist are percentage points around 200% heavy base; 150% floor when bonus does not overcome resist. */
    fun heavyDamageMultiplier(dealtPct: Double, resistPct: Double): Double {
        val candidate = 2.0 + (dealtPct - resistPct) / 100.0
        return maxOf(1.5, candidate)
    }

    fun expectedDamagePerCast(
        perHit: Double,
        hitCount: Int,
        hitP: Double,
        critP: Double,
        heavyP: Double,
        critEligible: Boolean,
        heavyEligible: Boolean,
        critDamageMult: Double?,
        heavyDamageMult: Double?,
    ): Double {
        val critMult = if (critEligible) critDamageMult ?: 1.0 else 1.0
        val heavyMult = if (heavyEligible) heavyDamageMult ?: 1.0 else 1.0
        val procBonus = critP * (critMult - 1.0) + heavyP * (heavyMult - 1.0)
        return perHit * hitCount * hitP * (1.0 + procBonus)
    }

    fun skillDamageResistPct(sdr: Double): Double {
        if (sdr <= 0) return 0.0
        return sdr / (sdr + 700)
    }

    fun cooldownReduction(cooldownSpeedPct: Double): Double {
        val speed = maxOf(0.0, cooldownSpeedPct) / 100.0
        return 1.0 - 1.0 / (1.0 + speed)
    }

    fun defenseMitigation(defense: Double, k: Double = 2500.0): Double {
        if (defense <= 0) return 0.0
        return defense / (defense + k)
    }

    fun healingCritChance(crit: Double): Double {
        if (crit <= 0) return 0.0
        return crit / (crit + 6000)
    }

    fun expectedHeavyChance(hit: Double, heavy: Double): Double = hit * heavy

    enum class PairKind { Hit, Crit, Heavy, Cc }

    fun capsFor(
        mode: CombatMode,
        pair: PairKind,
        ruleset: CombatRulesetSnapshot? = null,
    ): GapCap? {
        if (mode == CombatMode.Pve) return null
        val rs = ruleset ?: CombatRulesetRegistry.defaultRuleset()
        val caps = CombatRulesetRegistry.pvpCaps(rs, mode)
        return when (pair) {
            PairKind.Hit -> caps.hit
            PairKind.Crit -> caps.crit
            PairKind.Heavy -> caps.heavy
            PairKind.Cc -> caps.cc
        }
    }

    enum class MarginalPair { Hit, Crit, Heavy, Evasion, Endurance, Hae }

    fun marginalBenefitPerIncrement(
        offense: Double,
        defense: Double,
        pair: MarginalPair,
        cap: GapCap?,
        increment: Double = 100.0,
    ): Double {
        val step = increment.coerceAtLeast(1.0)
        val before = pairChance(offense, defense, pair, cap)
        val after = when (pair) {
            MarginalPair.Evasion, MarginalPair.Endurance, MarginalPair.Hae ->
                pairChance(offense, defense + step, pair, cap)
            else -> pairChance(offense + step, defense, pair, cap)
        }
        return after - before
    }

    fun marginalBenefitPer100(
        offense: Double,
        defense: Double,
        pair: MarginalPair,
        cap: GapCap?,
    ): Double = marginalBenefitPerIncrement(offense, defense, pair, cap, 100.0)

    private fun pairChance(
        offense: Double,
        defense: Double,
        pair: MarginalPair,
        cap: GapCap?,
    ): Double = when (pair) {
        MarginalPair.Hit -> hitChance(offense, defense, cap)
        MarginalPair.Crit -> critChance(offense, defense, cap)
        MarginalPair.Heavy -> heavyAttackChance(offense, defense, cap)
        MarginalPair.Evasion -> evasionChance(defense, offense, cap)
        MarginalPair.Endurance -> 1.0 - critChance(offense, defense, cap)
        MarginalPair.Hae -> 1.0 - heavyAttackChance(offense, defense, cap)
    }
}