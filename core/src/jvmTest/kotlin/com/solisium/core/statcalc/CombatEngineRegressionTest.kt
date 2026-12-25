package com.solisium.core.statcalc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CombatEngineRegressionTest {
    @Test
    fun damageDoesNotUseHitRatingOver1000() {
        val build = StatCalcPresets.createPredatorBuild()
        val breakdown = CombatAnalysisEngine.aggregate(
            build,
            CombatRulesetRegistry.defaultRuleset(),
            StatCalcFormulaConfig.defaultThresholds,
            StatCalcFormulaConfig.defaultPerPoint,
        )
        val skill = DamageSkillDefinition(
            id = "t",
            name = "Test",
            weapon = WeaponFamily.Greatsword.label,
            baseDamage = 1000.0,
            coefficient = 1.0,
            hitCount = 1,
            damageType = DamageType.Melee,
            critEligible = false,
            heavyEligible = false,
            confidence = FormulaStatus.Estimated,
            notes = "test",
        )
        val unknown = DamageSimulator.simulate(
            breakdown,
            OpponentProfile("x", "x", false, "", emptyMap()),
            StatCalcPresets.defaultCombatInputs(),
            listOf(skill),
            CombatRulesetRegistry.defaultRuleset(),
        )
        assertTrue(unknown.defenderRequired)
        assertNull(unknown.lines.single().expectedDamagePerCast)

        val opponent = StatCalcPresets.defaultOpponents().first { it.id == "balanced-pvp" }
        val inputs = StatCalcPresets.defaultCombatInputs().copy(
            opponentContext = PvpOpponentContext.ScenarioSimulation,
            includePvpStats = false,
        )
        val dmgSrc = java.nio.file.Files.readString(
            java.nio.file.Path.of("/agent/repos/solisium-autopilot/core/src/commonMain/kotlin/com/solisium/core/statcalc/DamageSimulator.kt"),
        )
        assertTrue(!dmgSrc.contains("/ 1000"), "Must not treat hit rating / 1000 as probability")
        assertTrue(!dmgSrc.contains("1.0 + critP"), "Must not use unverified 1+critP damage multiplier")
        assertTrue(!dmgSrc.contains("heavyP * 0.5"), "Must not use unverified heavyP*0.5 multiplier")
        val withDef = DamageSimulator.simulate(
            breakdown,
            opponent,
            inputs,
            listOf(skill),
            CombatRulesetRegistry.defaultRuleset(),
        )
        val stepText = withDef.lines.single().steps.joinToString(" ")
        assertTrue(stepText.contains("hitP="), "Uses probability engine hitP")
    }

    @Test
    fun optimizerUsesPerPointTableNotHardcodedStrengthTwo() {
        val src = java.nio.file.Files.readString(
            java.nio.file.Path.of("/agent/repos/solisium-autopilot/core/src/commonMain/kotlin/com/solisium/core/statcalc/BuildOptimizer.kt"),
        )
        assertTrue(!src.contains("Strength, AttributeId.Dexterity -> 2.0"), "No hardcoded +2 hit mapping")
        val build = StatCalcPresets.createPredatorBuild()
        val breakdown = CombatAnalysisEngine.aggregate(
            build,
            CombatRulesetRegistry.defaultRuleset(),
            StatCalcFormulaConfig.defaultThresholds,
            StatCalcFormulaConfig.defaultPerPoint,
        )
        val opponent = StatCalcPresets.defaultOpponents().first { it.id == "balanced-pvp" }
        val inputs = StatCalcPresets.defaultCombatInputs().copy(
            opponentContext = PvpOpponentContext.ScenarioSimulation,
        )
        val rows = BuildOptimizer.suggestSpecExchanges(
            breakdown,
            opponent,
            inputs,
            CombatRulesetRegistry.defaultRuleset(),
            perPoint = StatCalcFormulaConfig.defaultPerPoint,
        )
        assertTrue(rows.any { it.exchangeId == "dex-for-str" })
        val endEx = rows.first { it.exchangeId == "offense-for-endurance" }
        assertNotNull(endEx.opponentCritVsYouBefore)
        assertNotNull(endEx.opponentCritVsYouAfter)
    }

    @Test
    fun rulesetChangeAltersArenaHitChance() {
        val hit = 1798.9
        val eva = 1200.0
        val current = CombatRulesetRegistry.defaultRuleset()
        val legacy = CombatRulesetRegistry.resolve(CombatRulesetRegistry.PRE_412_ID, emptyList())
        val capNow = CombatFormulas.capsFor(CombatMode.Arena, CombatFormulas.PairKind.Hit, current)
        val capLegacy = CombatFormulas.capsFor(CombatMode.Arena, CombatFormulas.PairKind.Hit, legacy)
        val pNow = CombatFormulas.hitChance(hit, eva, capNow, current.hitCurveK)
        val pLegacy = CombatFormulas.hitChance(hit, eva, capLegacy, legacy.hitCurveK)
        assertTrue(pNow != pLegacy || capNow != capLegacy)
    }

    @Test
    fun stateRoundTripPreservesBuild() {
        val state = StatCalcPresets.freshState()
        val json = CombatDataExchange.exportState(state)
        val loaded = CombatDataExchange.importState(json)
        assertNotNull(loaded)
        assertEquals(state.builds.size, loaded.builds.size)
        assertEquals(state.activeBuildId, loaded.activeBuildId)
    }
}