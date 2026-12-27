package com.solisium.core.statcalc

object AttributeCalculator {
    fun clampAttribute(value: Int): Int =
        value.coerceIn(0, CombatFormulas.ATTRIBUTE_CAP)

    fun reachedThresholds(
        attribute: AttributeId,
        value: Int,
        thresholds: List<AttributeThreshold>,
    ): List<AttributeThreshold> =
        thresholds
            .filter { it.attribute == attribute && value >= it.value }
            .sortedBy { it.value }

    fun nextThreshold(
        attribute: AttributeId,
        value: Int,
        thresholds: List<AttributeThreshold>,
    ): AttributeThreshold? =
        thresholds
            .filter { it.attribute == attribute && it.value > value }
            .minByOrNull { it.value }

    fun thresholdBonuses(
        attributes: Map<AttributeId, Int>,
        thresholds: List<AttributeThreshold>,
    ): Map<String, Double> {
        val totals = mutableMapOf<String, Double>()
        for ((attribute, attrValue) in attributes) {
            for (threshold in reachedThresholds(attribute, attrValue, thresholds)) {
                for ((statId, bonus) in threshold.bonuses) {
                    totals[statId] = (totals[statId] ?: 0.0) + bonus
                }
            }
        }
        return totals
    }

    fun perPointBonuses(
        attributes: Map<AttributeId, Int>,
        perPoint: List<PerPointBonus>,
    ): Map<String, Double> {
        val totals = mutableMapOf<String, Double>()
        for (row in perPoint) {
            val points = attributes[row.attribute] ?: 0
            totals[row.statId] = (totals[row.statId] ?: 0.0) + points * row.perPoint
        }
        return totals
    }

    fun distanceToNext(
        attribute: AttributeId,
        value: Int,
        thresholds: List<AttributeThreshold>,
    ): Int? {
        val next = nextThreshold(attribute, value, thresholds) ?: return null
        return next.value - value
    }
}