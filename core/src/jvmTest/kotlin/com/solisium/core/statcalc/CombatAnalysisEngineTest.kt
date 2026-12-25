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
        val ruleset = CombatRulesetRegistry.defaultRuleset()
        val breakdown = CombatAnalysisEngine.aggregate(
            build,
            ruleset,
            StatCalcFormulaConfig.defaultThresholds,
            StatCalcFormulaConfig.defaultPerPoint,
        )
        val inputs = StatCalcPresets.defaultCombatInputs()
        val result = PvpMatchupSimulator.simulate(build.id, breakdown, null, inputs, ruleset)
        assertTrue(result.attackerOnly)
        assertTrue(result.probabilities.all { it.chance == null })
    }

    @Test
    fun twoBuiltinRulesetsExist() {
        assertTrue(CombatRulesetRegistry.builtinRulesets().size >= 2)
    }
}