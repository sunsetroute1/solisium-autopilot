package com.solisium.core.statcalc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CombatAnalysisEngineTest {
    @Test
    fun rulesetRegistryNeverOverwritesBuiltin() {
        val clone = CombatRulesetRegistry.defaultRuleset().copy(notes = "overwrite attempt")
        val merged = CombatRulesetRegistry.registerCustom(emptyList(), clone)
        assertTrue(merged.isEmpty())
    }

    @Test
    fun unknownMatchupIsAttackerOnly() {
        val build = StatCalcPresets.createPredatorBuild()
        val breakdown = StatAggregationEngine.aggregate(
            build,
            StatCalcFormulaConfig.defaultThresholds,
            StatCalcFormulaConfig.defaultPerPoint,
        )
        val ruleset = CombatRulesetRegistry.defaultRuleset()
        val inputs = StatCalcPresets.defaultCombatInputs()
        val result = PvpMatchupSimulator.simulate(build.id, breakdown, null, inputs, ruleset)
        assertTrue(result.attackerOnly)
        assertTrue(result.probabilities.all { it.chance == null })
    }

    @Test
    fun damageSimulationTaggedExperimental() {
        val build = StatCalcPresets.createPredatorBuild()
        val breakdown = StatAggregationEngine.aggregate(
            build,
            StatCalcFormulaConfig.defaultThresholds,
            StatCalcFormulaConfig.defaultPerPoint,
        )
        val sim = DamageSimulator.simulate(
            breakdown,
            StatCalcPresets.defaultCombatInputs(),
            DamageSimulator.defaultSkillStubs(),
            CombatRulesetRegistry.defaultRuleset(),
        )
        assertTrue(sim.totalExpectedPerRotation >= 0.0)
        assertEquals(AnalysisKind.DamageSimulation, sim.analysisKind)
    }

    @Test
    fun storeRoundTripV4Fields() {
        val state = StatCalcPresets.freshState().copy(
            customRulesets = emptyList(),
            activeRulesetId = CombatRulesetRegistry.DEFAULT_ID,
        )
        val store = StatCalcStore(home = java.nio.file.Files.createTempDirectory("statcalc").resolve(".solisium"))
        store.save(state)
        val loaded = store.load()
        assertEquals(4, loaded?.version)
        assertEquals(CombatRulesetRegistry.DEFAULT_ID, loaded?.activeRulesetId)
    }
}