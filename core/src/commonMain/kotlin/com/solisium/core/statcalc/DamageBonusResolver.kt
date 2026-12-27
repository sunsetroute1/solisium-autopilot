package com.solisium.core.statcalc

object DamageBonusResolver {
    fun resolve(
        breakdown: Map<String, StatBreakdown>,
        opponent: OpponentProfile?,
        config: DamageSimulationConfig,
        defenderKnown: Boolean,
    ): ResolvedDamageMultipliers {
        val notes = mutableListOf<String>()
        val dealtCrit = config.critDamageDealtPct
            ?: if (config.useSheetDamageBonuses) StatAggregationEngine.statValue(breakdown, "criticalDamage") else null
        val dealtHeavy = config.heavyDamageDealtPct
            ?: if (config.useSheetDamageBonuses) StatAggregationEngine.statValue(breakdown, "heavyAttackDamage") else null
        val resistCrit = if (defenderKnown) {
            config.critDamageResistPct
                ?: if (config.useSheetDamageBonuses) opponent?.stats?.get("criticalDamageResistance") else null
        } else null
        val resistHeavy = if (defenderKnown) {
            config.heavyDamageResistPct
                ?: if (config.useSheetDamageBonuses) opponent?.stats?.get("heavyAttackDamageResistance") else null
        } else null

        val critMult = if (dealtCrit != null && resistCrit != null) {
            CombatFormulas.criticalDamageMultiplier(dealtCrit, resistCrit)
        } else {
            notes += "Crit damage multiplier omitted — need sheet or override dealt % and defender resist %."
            null
        }
        val heavyMult = if (dealtHeavy != null && resistHeavy != null) {
            CombatFormulas.heavyDamageMultiplier(dealtHeavy, resistHeavy)
        } else {
            notes += "Heavy damage multiplier omitted — need sheet or override dealt % and defender resist %."
            null
        }
        return ResolvedDamageMultipliers(
            critDamage = critMult,
            heavyDamage = heavyMult,
            critSourced = critMult != null,
            heavySourced = heavyMult != null,
            notes = notes,
        )
    }
}