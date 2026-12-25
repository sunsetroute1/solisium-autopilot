package com.solisium.core.statcalc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StatCalcFormulasTest {
    @Test
    fun hitIsFullWhenHitAtLeastEvasion() {
        assertEquals(1.0, CombatFormulas.hitChance(1800.0, 1032.0))
        assertEquals(0.0, CombatFormulas.evasionChance(1032.0, 1800.0))
    }

    @Test
    fun predatorMeleeHitVsBalancedArenaIsFullHit() {
        val hit = 1798.9
        val eva = 1200.0
        val ruleset = CombatRulesetRegistry.defaultRuleset()
        val cap = CombatFormulas.capsFor(CombatMode.Arena, CombatFormulas.PairKind.Hit, ruleset)
        val p = CombatFormulas.hitChance(hit, eva, cap, ruleset.hitCurveK)
        assertEquals(1.0, p, 1e-9, "Hit ≥ Evasion with gap inside Arena cap is 100% miss curve")
    }

    @Test
    fun evasionUsesThousandCurve() {
        assertEquals(900.0 / 1900.0, CombatFormulas.evasionChance(1900.0, 1000.0), 1e-9)
        assertEquals(1.0 - 900.0 / 1900.0, CombatFormulas.hitChance(1000.0, 1900.0), 1e-9)
    }

    @Test
    fun critVsEndurance() {
        assertEquals(0.0, CombatFormulas.critChance(2000.0, 2500.0))
        assertEquals(0.0, CombatFormulas.critChance(2500.0, 2500.0))
        assertEquals(380.5 / 1380.5, CombatFormulas.critChance(2880.5, 2500.0), 1e-9)
        assertEquals(500.0 / 1500.0, CombatFormulas.glanceChance(2500.0, 2000.0), 1e-9)
    }

    @Test
    fun heavyAttackVsHae() {
        assertEquals(0.0, CombatFormulas.heavyAttackChance(800.0, 800.0))
        assertEquals(0.0, CombatFormulas.heavyAttackChance(700.0, 900.0))
        assertEquals(0.5, CombatFormulas.heavyAttackChance(1000.0, 0.0), 1e-9)
        assertEquals(400.0 / 1400.0, CombatFormulas.heavyAttackChance(800.0, 400.0), 1e-9)
    }

    @Test
    fun ccLandChanceTables() {
        assertEquals(0.35, CombatFormulas.ccLandChance(500.0, 750.0, 0.7), 1e-9)
        assertEquals(0.7, CombatFormulas.ccLandChance(500.0, 500.0, 0.7), 1e-9)
        assertEquals(0.9, CombatFormulas.ccLandChance(500.0, 0.0, 0.7), 1e-9)
    }

    @Test
    fun supportFormulas() {
        assertEquals(0.5, CombatFormulas.skillDamageBoostPct(1000.0), 1e-9)
        assertEquals(0.5, CombatFormulas.skillDamageResistPct(700.0), 1e-9)
        assertEquals(0.5, CombatFormulas.cooldownReduction(100.0), 1e-9)
        assertEquals(0.5, CombatFormulas.defenseMitigation(2500.0), 1e-9)
        assertEquals(0.5, CombatFormulas.healingCritChance(6000.0), 1e-9)
        assertEquals(-1000.0, CombatFormulas.clampGap(-2500.0, GapCap(1500.0, -1000.0)))
        assertTrue(CombatFormulas.marginalBenefitPer100(1000.0, 1800.0, CombatFormulas.MarginalPair.Hit, null) > 0)
    }

    @Test
    fun attributes() {
        assertEquals(130, AttributeCalculator.clampAttribute(140))
        assertEquals(120, AttributeCalculator.nextThreshold(AttributeId.Dexterity, 110, StatCalcFormulaConfig.defaultThresholds)?.value)
        assertEquals(10, AttributeCalculator.distanceToNext(AttributeId.Dexterity, 110, StatCalcFormulaConfig.defaultThresholds))
        val bonuses = AttributeCalculator.thresholdBonuses(
            mapOf(
                AttributeId.Strength to 107,
                AttributeId.Dexterity to 110,
                AttributeId.Wisdom to 36,
                AttributeId.Perception to 73,
                AttributeId.Fortitude to 18,
            ),
            StatCalcFormulaConfig.defaultThresholds,
        )
        assertEquals(750.0 + 900.0 + 450.0 + 450.0 + 600.0, bonuses["maxHealth"])
        assertEquals(4.0, bonuses["attackSpeedPct"])
    }

    @Test
    fun pvpHitCapArena1500() {
        val cap = StatCalcFormulaConfig.pvpGapCaps(CombatMode.Arena).hit
        assertEquals(1500.0, cap.max)
        assertEquals(-1000.0, cap.min)
        val chance = CombatFormulas.hitChance(5000.0, 0.0, cap)
        val capped = CombatFormulas.hitChance(1500.0, 0.0, cap)
        assertEquals(chance, capped, 1e-9)
    }

    @Test
    fun pvpOpenWorldCap4500() {
        val cap = StatCalcFormulaConfig.pvpGapCaps(CombatMode.OpenWorld).hit
        assertEquals(4500.0, cap.max)
        assertEquals(-3000.0, cap.min)
    }

    @Test
    fun unknownOpponentShowsNoProbabilities() {
        val build = StatCalcPresets.createPredatorBuild()
        val breakdown = BuildAggregator.aggregateBuild(
            build,
            StatCalcFormulaConfig.defaultThresholds,
            StatCalcFormulaConfig.defaultPerPoint,
        )
        val opponent = StatCalcPresets.defaultOpponents().first()
        val inputs = StatCalcPresets.defaultCombatInputs().copy(opponentContext = PvpOpponentContext.Unknown)
        val results = CombatEvaluator.evaluateCombat(breakdown, opponent, inputs)
        assertTrue(results.all { it.chance == null })
        assertTrue(results.any { it.offense != null })
    }

    @Test
    fun scenarioSimulationIsHypothetical() {
        val build = StatCalcPresets.createPredatorBuild()
        val breakdown = BuildAggregator.aggregateBuild(
            build,
            StatCalcFormulaConfig.defaultThresholds,
            StatCalcFormulaConfig.defaultPerPoint,
        )
        val opponent = StatCalcPresets.defaultOpponents().first { it.id == "balanced-pvp" }
        val inputs = StatCalcPresets.defaultCombatInputs().copy(opponentContext = PvpOpponentContext.ScenarioSimulation)
        val results = CombatEvaluator.evaluateCombat(breakdown, opponent, inputs)
        assertTrue(results.any { it.chance != null })
        assertTrue(results.all { it.hypothetical })
    }

    @Test
    fun dummySessionMetrics() {
        val session = DummyTestSession(
            id = "t",
            buildId = "b",
            dummyType = DummyType.StandardPractice,
            weaponNotes = "",
            characterStatsSnapshot = emptyMap(),
            skillRotation = "A-A-Skill",
            buffsDebuffs = "",
            durationSec = 60.0,
            rotationSec = 12.0,
            totalDamage = 120_000.0,
            attackCount = 40,
            criticalHits = 10,
            heavyAttacks = 5,
            glancingHits = 1,
            damageValues = listOf(2500.0, 3200.0, 1800.0),
            notes = "",
        )
        val m = DummyTesting.analyze(session)
        assertEquals(7500.0 / 60.0, m.dps!!, 1e-6)
        assertEquals(1800.0, m.minDamage!!, 1e-6)
        assertEquals(3200.0, m.maxDamage!!, 1e-6)
        assertEquals(0.25, m.critFrequency!!, 1e-6)
    }

    @Test
    fun equipmentAttributeBonusesRaiseEffectiveAttributes() {
        val build = StatCalcPresets.createPredatorBuild().copy(
            aggregationMode = AggregationMode.Equipment,
            equipment = listOf(
                EquipmentItem(
                    slot = "chest",
                    name = "Test chest",
                    enabled = true,
                    baseStats = emptyMap(),
                    traits = emptyMap(),
                    skillBonuses = emptyMap(),
                    attributeBonuses = mapOf(AttributeId.Strength to 25),
                ),
            ),
        )
        val effective = BuildAggregator.effectiveAttributes(build)
        assertEquals(130, effective[AttributeId.Strength])
        val bonusesWithGear = AttributeCalculator.thresholdBonuses(
            effective,
            StatCalcFormulaConfig.defaultThresholds,
        )
        val bonusesSheetOnly = AttributeCalculator.thresholdBonuses(
            build.attributes,
            StatCalcFormulaConfig.defaultThresholds,
        )
        assertTrue(
            (bonusesWithGear["maxHealth"] ?: 0.0) > (bonusesSheetOnly["maxHealth"] ?: 0.0),
        )
    }

    @Test
    fun predatorSheetAggregation() {
        val build = StatCalcPresets.createPredatorBuild()
        val breakdown = BuildAggregator.aggregateBuild(
            build,
            StatCalcFormulaConfig.defaultThresholds,
            StatCalcFormulaConfig.defaultPerPoint,
        )
        assertEquals(2880.5, BuildAggregator.statValue(breakdown, "meleeCriticalHitChance"))
        assertEquals(880.0, BuildAggregator.statValue(breakdown, "rangedHeavyAttackChance"))
        assertEquals(565.0, BuildAggregator.statValue(breakdown, "rangedHeavyAttackEvasion"))
        assertEquals("sheet", breakdown.getValue("meleeCriticalHitChance").contributions.first().source)
        assertTrue(build.equipment.all { it.baseStats.isEmpty() })
    }

    @Test
    fun combatEvaluation() {
        val build = StatCalcPresets.createPredatorBuild()
        val breakdown = BuildAggregator.aggregateBuild(
            build,
            StatCalcFormulaConfig.defaultThresholds,
            StatCalcFormulaConfig.defaultPerPoint,
        )
        val opponent = StatCalcPresets.defaultOpponents().first { it.id == "high-endurance" }
        val results = CombatEvaluator.evaluateCombat(
            breakdown,
            opponent,
            CombatInputs(
                mode = CombatMode.Pve,
                damageType = DamageType.Melee,
                facing = Facing.None,
                includePvpStats = false,
                includeBossStats = false,
                includeDirectional = false,
                skillBaseCcChance = 0.7,
                opponentContext = PvpOpponentContext.ScenarioSimulation,
            ),
        )
        val crit = results.first { it.id == "crit" }
        assertEquals(380.5 / 1380.5, crit.chance!!, 1e-9)
    }

    @Test
    fun comparisonAndValidation() {
        val left = StatCalcPresets.createPredatorBuild()
        val right = StatCalcPresets.defaultBuilds()[1]
        val leftBreak = BuildAggregator.aggregateBuild(
            left, StatCalcFormulaConfig.defaultThresholds, StatCalcFormulaConfig.defaultPerPoint,
        )
        val rightBreak = BuildAggregator.aggregateBuild(
            right, StatCalcFormulaConfig.defaultThresholds, StatCalcFormulaConfig.defaultPerPoint,
        )
        val comparison = BuildComparer.compareBuilds(
            left, right, leftBreak, rightBreak,
            StatCalcPresets.defaultOpponents()[4],
            StatCalcPresets.defaultCombatInputs(),
        )
        assertTrue(comparison.implications.isNotEmpty())
        assertTrue(
            StatCalcValidate.validateAttributes(
                mapOf(
                    AttributeId.Strength to 107,
                    AttributeId.Dexterity to 110,
                    AttributeId.Wisdom to 36,
                    AttributeId.Perception to 73,
                    AttributeId.Fortitude to 18,
                ),
            ).isEmpty(),
        )
        assertEquals(null, StatCalcValidate.parseNumber(""))
        assertEquals(12.5, StatCalcValidate.parseNumber("12.5"))
    }
}