package com.solisium.core.statcalc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class SheetOwnerLabelsTest {
    @Test
    fun neutralNameWhenOwnerBlank() {
        assertEquals("Predator — Your sheet", SheetOwnerLabels.predatorBuildName(null))
        assertEquals("Predator — Your sheet", SheetOwnerLabels.predatorBuildName("   "))
        assertFalse(SheetOwnerLabels.predatorExampleNote(null).contains("Morgan"))
    }

    @Test
    fun personalizedBuildName() {
        assertEquals("Predator — Alex's sheet", SheetOwnerLabels.predatorBuildName("Alex"))
    }

    @Test
    fun migratesLegacyId() {
        val legacy = StatCalcPresets.createPredatorBuild().copy(id = SheetOwnerLabels.LEGACY_PREDATOR_BUILD_ID)
        val updated = SheetOwnerLabels.applyPredatorExampleLabels(legacy, "Sam")
        assertEquals(SheetOwnerLabels.PREDATOR_EXAMPLE_BUILD_ID, updated.id)
        assertEquals("Predator — Sam's sheet", updated.name)
    }
}