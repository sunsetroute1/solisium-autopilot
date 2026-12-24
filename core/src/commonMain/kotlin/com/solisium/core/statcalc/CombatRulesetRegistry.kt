package com.solisium.core.statcalc

/**
 * Versioned combat rules — independent of UI. Built-in rulesets are immutable;
 * persisted custom rulesets are append-only ([registerCustom] never overwrites).
 */
object CombatRulesetRegistry {
    const val DEFAULT_ID = "global-na-2026-12"

    fun defaultRuleset(): CombatRulesetSnapshot = builtinRulesets().first { it.id == DEFAULT_ID }

    fun resolve(id: String, custom: List<CombatRulesetSnapshot> = emptyList()): CombatRulesetSnapshot =
        allRulesets(custom).firstOrNull { it.id == id } ?: defaultRuleset()

    fun allRulesets(custom: List<CombatRulesetSnapshot>): List<CombatRulesetSnapshot> {
        val built = builtinRulesets()
        val extra = custom.filter { c -> built.none { it.id == c.id } }
        return built + extra
    }

    fun registerCustom(
        existing: List<CombatRulesetSnapshot>,
        candidate: CombatRulesetSnapshot,
    ): List<CombatRulesetSnapshot> {
        if (builtinRulesets().any { it.id == candidate.id }) return existing
        if (existing.any { it.id == candidate.id }) return existing
        return existing + candidate
    }

    fun pvpCaps(ruleset: CombatRulesetSnapshot, mode: CombatMode): StatCalcFormulaConfig.PvpCaps = when (mode) {
        CombatMode.Pve -> error("PvE has no gap caps")
        CombatMode.OpenWorld, CombatMode.GuildVsGuild, CombatMode.Siege -> StatCalcFormulaConfig.PvpCaps(
            ruleset.openWorldHitCap,
            ruleset.openWorldCritCap,
            ruleset.openWorldHeavyCap,
            ruleset.openWorldCcCap,
        )
        CombatMode.Battlegrounds -> StatCalcFormulaConfig.PvpCaps(
            ruleset.battlegroundsHitCap,
            ruleset.battlegroundsCritCap,
            ruleset.battlegroundsHeavyCap,
            ruleset.battlegroundsCcCap,
        )
        CombatMode.Arena -> StatCalcFormulaConfig.PvpCaps(
            ruleset.arenaHitCap,
            ruleset.arenaCritCap,
            ruleset.arenaHeavyCap,
            ruleset.arenaCcCap,
        )
    }

    fun builtinRulesets(): List<CombatRulesetSnapshot> = listOf(globalNa202612())

    private fun globalNa202612(): CombatRulesetSnapshot {
        val ow = StatCalcFormulaConfig.pvpGapCaps(CombatMode.OpenWorld)
        val bg = StatCalcFormulaConfig.pvpGapCaps(CombatMode.Battlegrounds)
        val ar = StatCalcFormulaConfig.pvpGapCaps(CombatMode.Arena)
        return CombatRulesetSnapshot(
            id = DEFAULT_ID,
            gameVersion = "4.25",
            region = "Global/NA",
            effectiveDate = "2026-12-24",
            patchId = "update-4.25",
            status = RulesetStatus.ResearchPending,
            formulaConfigVersion = StatCalcFormulaConfig.FORMULA_CONFIG_VERSION,
            notes = "Research-pending bundle. Hit/Evasion BG/Arena caps follow official 4.12.0; Guild/Siege reuse Open World until verified.",
            openWorldHitCap = ow.hit,
            openWorldCritCap = ow.crit,
            openWorldHeavyCap = ow.heavy,
            openWorldCcCap = ow.cc,
            battlegroundsHitCap = bg.hit,
            battlegroundsCritCap = bg.crit,
            battlegroundsHeavyCap = bg.heavy,
            battlegroundsCcCap = bg.cc,
            arenaHitCap = ar.hit,
            arenaCritCap = ar.crit,
            arenaHeavyCap = ar.heavy,
            arenaCcCap = ar.cc,
        )
    }
}