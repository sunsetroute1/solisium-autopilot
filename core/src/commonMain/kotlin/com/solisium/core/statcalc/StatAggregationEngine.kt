package com.solisium.core.statcalc

/**
 * Raw stat aggregation only — no combat probabilities, dummy metrics, or PvP observations.
 */
object StatAggregationEngine {
    fun aggregate(
        build: CharacterBuild,
        thresholds: List<AttributeThreshold>,
        perPoint: List<PerPointBonus>,
    ): Map<String, StatBreakdown> = BuildAggregator.aggregateBuild(build, thresholds, perPoint)

    fun warnings(build: CharacterBuild): List<String> = BuildAggregator.aggregationWarnings(build)

    fun snapshotCombatStats(breakdown: Map<String, StatBreakdown>): Map<String, Double> =
        BuildAggregator.snapshotCombatStats(breakdown)

    fun effectiveAttributes(build: CharacterBuild): Map<AttributeId, Int> =
        BuildAggregator.effectiveAttributes(build)

    fun statValue(breakdown: Map<String, StatBreakdown>, statId: String): Double? =
        BuildAggregator.statValue(breakdown, statId)
}