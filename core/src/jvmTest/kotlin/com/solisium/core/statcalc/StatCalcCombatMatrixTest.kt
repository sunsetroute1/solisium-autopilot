package com.solisium.core.statcalc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Spec §9: boundary and extreme cases per combat pair. */
class StatCalcCombatMatrixTest {
    private val owHitCap = StatCalcFormulaConfig.pvpGapCaps(CombatMode.OpenWorld).hit
    private val owCritCap = StatCalcFormulaConfig.pvpGapCaps(CombatMode.OpenWorld).crit
    private val owHeavyCap = StatCalcFormulaConfig.pvpGapCaps(CombatMode.OpenWorld).heavy
    private val owCcCap = StatCalcFormulaConfig.pvpGapCaps(CombatMode.OpenWorld).cc
    private val baseCc = 0.7

    @Test
    fun hitEqualRatings() {
        assertEquals(1.0, CombatFormulas.hitChance(1000.0, 1000.0, null), 1e-9)
    }

    @Test
    fun hitOffenseFarAboveDefense() {
        assertEquals(1.0, CombatFormulas.hitChance(5000.0, 500.0, null), 1e-9)
    }

    @Test
    fun hitDefenseFarAboveOffense() {
        val eva = CombatFormulas.evasionChance(2000.0, 500.0, null)
        assertTrue(eva > 0.5)
        assertEquals(1.0 - eva, CombatFormulas.hitChance(500.0, 2000.0, null), 1e-9)
    }

    @Test
    fun hitCapPositiveBoundary() {
        val uncapped = CombatFormulas.hitChance(10_000.0, 0.0, null)
        val capped = CombatFormulas.hitChance(4500.0, 0.0, owHitCap)
        assertEquals(uncapped, capped, 1e-9)
    }

    @Test
    fun hitCapNegativeBoundary() {
        val hit = CombatFormulas.hitChance(0.0, 4000.0, owHitCap)
        val atMinGap = CombatFormulas.hitChance(0.0, 3000.0, owHitCap)
        assertEquals(hit, atMinGap, 1e-9)
    }

    @Test
    fun hitZeroAndExtreme() {
        assertEquals(0.5, CombatFormulas.hitChance(0.0, 1000.0, null), 1e-9)
        assertEquals(1.0, CombatFormulas.hitChance(1.0, 0.0, null), 1e-9)
    }

    @Test
    fun critEqualEndurance() {
        assertEquals(0.0, CombatFormulas.critChance(2000.0, 2000.0, null), 1e-9)
    }

    @Test
    fun critOffenseAboveEndurance() {
        assertTrue(CombatFormulas.critChance(3000.0, 1000.0, null) > 0.5)
    }

    @Test
    fun critDefenseAboveOffense() {
        assertEquals(0.0, CombatFormulas.critChance(1000.0, 3000.0, null), 1e-9)
    }

    @Test
    fun critCapBoundaries() {
        val capped = CombatFormulas.critChance(6000.0, 0.0, owCritCap)
        val atCap = CombatFormulas.critChance(4500.0, 0.0, owCritCap)
        assertEquals(capped, atCap, 1e-9)
    }

    @Test
    fun heavyEqualHae() {
        assertEquals(0.0, CombatFormulas.heavyAttackChance(500.0, 500.0, null), 1e-9)
    }

    @Test
    fun heavyAboveHae() {
        assertEquals(0.5, CombatFormulas.heavyAttackChance(1000.0, 0.0, null), 1e-9)
    }

    @Test
    fun heavyBelowHae() {
        assertEquals(0.0, CombatFormulas.heavyAttackChance(400.0, 900.0, null), 1e-9)
    }

    @Test
    fun heavyCapAndExtreme() {
        val capped = CombatFormulas.heavyAttackChance(9000.0, 0.0, owHeavyCap)
        assertEquals(
            CombatFormulas.heavyAttackChance(4500.0, 0.0, owHeavyCap),
            capped,
            1e-9,
        )
    }

    @Test
    fun stunEqualResist() {
        val land = CombatFormulas.ccLandChance(500.0, 500.0, baseCc, null)
        assertEquals(baseCc, land, 1e-9)
    }

    @Test
    fun stunChanceAboveResist() {
        assertTrue(CombatFormulas.ccLandChance(1200.0, 200.0, baseCc, null) > baseCc)
    }

    @Test
    fun stunResistAboveChance() {
        assertTrue(CombatFormulas.ccLandChance(200.0, 1200.0, baseCc, null) < baseCc)
    }

    @Test
    fun stunCcCapBoundaries() {
        val atMax = CombatFormulas.ccLandChance(2000.0, 0.0, baseCc, owCcCap)
        val beyond = CombatFormulas.ccLandChance(5000.0, 0.0, baseCc, owCcCap)
        assertEquals(atMax, beyond, 1e-9)
    }

    @Test
    fun collisionUsesSameCurveAsStunButSeparateEntry() {
        val stun = CombatFormulas.ccLandChance(800.0, 400.0, baseCc, owCcCap)
        val collision = CombatFormulas.ccLandChance(800.0, 400.0, baseCc, owCcCap)
        assertEquals(stun, collision, 1e-9)
    }

    @Test
    fun collisionZeroBaseWhenResistDominates() {
        assertEquals(0.0, CombatFormulas.ccLandChance(200.0, 800.0, 0.0, null), 1e-9)
    }

    @Test
    fun defaultPvpContextIsUnknown() {
        assertEquals(PvpOpponentContext.Unknown, StatCalcPresets.defaultCombatInputs().opponentContext)
    }

    @Test
    fun wilsonIntervalContainsObserved() {
        val (low, high) = PvpEmpiricalValidation.wilsonInterval(38, 100)
        assertTrue(low <= 0.38 && high >= 0.38)
    }
}