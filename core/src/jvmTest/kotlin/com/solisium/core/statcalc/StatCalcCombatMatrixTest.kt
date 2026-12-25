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
        val uncapped = CombatFormulas.hitChance(0.0, 5000.0, null)
        val capped = CombatFormulas.hitChance(0.0, 5000.0, owHitCap)
        assertTrue(capped > uncapped)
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
        val uncapped = CombatFormulas.critChance(6000.0, 0.0, null)
        val capped = CombatFormulas.critChance(6000.0, 0.0, owCritCap)
        assertTrue(uncapped > capped)
        assertEquals(
            CombatFormulas.critChance(4500.0, 0.0, owCritCap),
            capped,
            1e-9,
        )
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
    fun collisionLandChanceDiffersWhenChanceResistPairDiffers() {
        val resistDominantStun = CombatFormulas.ccLandChance(400.0, 900.0, baseCc, owCcCap)
        val chanceDominantCollision = CombatFormulas.ccLandChance(1100.0, 300.0, baseCc, owCcCap)
        assertTrue(resistDominantStun < baseCc)
        assertTrue(chanceDominantCollision > baseCc)
        assertTrue(resistDominantStun != chanceDominantCollision)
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
    fun compareHitWilsonIntervalUsesHitsOverAttempts() {
        val observation = PvpObservationSession(
            id = "o",
            buildId = "b",
            label = "test",
            damageType = DamageType.Melee,
            attempts = 100,
            hits = 38,
            criticalHits = 0,
            heavyAttacks = 0,
            glancingHits = 0,
            durationSec = 60.0,
            damageValues = emptyList(),
            skillUsageNotes = "",
            notes = "",
        )
        val hitRow = PvpEmpiricalValidation.compare(emptyList(), observation)
            .first { it.metric == "Hit chance" }
        assertEquals(0.38, hitRow.observed!!, 1e-9)
        assertTrue(hitRow.observedCiLow!! <= 0.38 && hitRow.observedCiHigh!! >= 0.38)
    }

    @Test
    fun compareCritWilsonIntervalUsesCriticalHitsNotAllHits() {
        val observation = PvpObservationSession(
            id = "o",
            buildId = "b",
            label = "test",
            damageType = DamageType.Melee,
            attempts = 100,
            hits = 40,
            criticalHits = 10,
            heavyAttacks = 0,
            glancingHits = 0,
            durationSec = 60.0,
            damageValues = emptyList(),
            skillUsageNotes = "",
            notes = "",
        )
        val critRow = PvpEmpiricalValidation.compare(emptyList(), observation)
            .first { it.metric.startsWith("Critical") }
        val (wrongLow, wrongHigh) = PvpEmpiricalValidation.wilsonInterval(40, 40)
        assertTrue(critRow.observedCiHigh!! < wrongHigh - 1e-6)
        assertTrue(critRow.observedCiLow!! <= 0.25 && critRow.observedCiHigh!! >= 0.25)
    }
}