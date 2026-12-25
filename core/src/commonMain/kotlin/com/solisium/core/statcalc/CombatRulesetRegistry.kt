package com.solisium.core.statcalc

/**
 * Versioned combat rules — independent of UI. Built-in rulesets are immutable;
 * persisted custom rulesets are append-only ([registerCustom] never overwrites).
 */
object CombatRulesetRegistry {
    const val DEFAULT_ID = "global-na-2026-12"
    const val PRE_412_ID = "global-na-pre-4.12.0-bg-hit"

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

    fun formulaRecords(ruleset: CombatRulesetSnapshot): List<FormulaRecord> =
        StatCalcFormulaConfig.formulas

    fun thresholdsFor(ruleset: CombatRulesetSnapshot, saved: List<AttributeThreshold>): List<AttributeThreshold> =
        saved.ifEmpty { StatCalcFormulaConfig.defaultThresholds }

    fun perPointFor(ruleset: CombatRulesetSnapshot, saved: List<PerPointBonus>): List<PerPointBonus> =
        saved.ifEmpty { StatCalcFormulaConfig.defaultPerPoint }

    fun builtinRulesets(): List<CombatRulesetSnapshot> = listOf(
        globalNa202612(),
        globalNaPre412BgHit(),
    )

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
            notes = "Current bundle: BG/Arena Hit/Evasion caps per official 4.12.0 (+1500/-1000). Formulas/thresholds from active saved config.",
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

    /** Preserved snapshot before 4.12.0 BG/Arena hit-evasion tightening (patch-note derived). */
    private fun globalNaPre412BgHit(): CombatRulesetSnapshot {
        val ow = StatCalcFormulaConfig.pvpGapCaps(CombatMode.OpenWorld)
        val bg = StatCalcFormulaConfig.pvpGapCaps(CombatMode.Battlegrounds)
        val ar = StatCalcFormulaConfig.pvpGapCaps(CombatMode.Arena)
        val legacyHit = ow.hit
        return CombatRulesetSnapshot(
            id = PRE_412_ID,
            gameVersion = "4.11",
            region = "Global/NA",
            effectiveDate = "2026-11-01",
            patchId = "pre-update-4.12.0",
            status = RulesetStatus.CommunityVerified,
            formulaConfigVersion = StatCalcFormulaConfig.FORMULA_CONFIG_VERSION,
            notes = "Immutable historical snapshot: Battleground/Arena Hit/Evasion caps match Open World (+4500/-3000) before 4.12.0 tightening. Other pairs unchanged from 3.28.0 bundle.",
            openWorldHitCap = ow.hit,
            openWorldCritCap = ow.crit,
            openWorldHeavyCap = ow.heavy,
            openWorldCcCap = ow.cc,
            battlegroundsHitCap = legacyHit,
            battlegroundsCritCap = bg.crit,
            battlegroundsHeavyCap = bg.heavy,
            battlegroundsCcCap = bg.cc,
            arenaHitCap = legacyHit,
            arenaCritCap = ar.crit,
            arenaHeavyCap = ar.heavy,
            arenaCcCap = ar.cc,
        )
    }
}