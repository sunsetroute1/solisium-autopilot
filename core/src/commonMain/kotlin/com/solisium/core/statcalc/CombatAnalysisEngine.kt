package com.solisium.core.statcalc

/**
 * Modular combat-analysis facade. Keeps sheet stats, probabilities, dummy data,
 * PvP observations, damage simulation, and hypotheticals separate.
 */
object CombatAnalysisEngine {
    fun ruleset(state: StatCalcSavedState): CombatRulesetSnapshot =
        CombatRulesetRegistry.resolve(state.activeRulesetId, state.customRulesets)

    fun aggregate(
        build: CharacterBuild,
        ruleset: CombatRulesetSnapshot,
        thresholds: List<AttributeThreshold>,
        perPoint: List<PerPointBonus>,
    ): Map<String, StatBreakdown> = StatAggregationEngine.aggregate(
        build,
        CombatRulesetRegistry.thresholdsFor(ruleset, thresholds),
        CombatRulesetRegistry.perPointFor(ruleset, perPoint),
    )

    fun combatProbabilities(
        breakdown: Map<String, StatBreakdown>,
        opponent: OpponentProfile,
        inputs: CombatInputs,
        ruleset: CombatRulesetSnapshot,
    ): List<ProbabilityResult> = CombatProbabilityEngine.evaluate(breakdown, opponent, inputs, ruleset)

    fun rawAttackerProbabilities(
        breakdown: Map<String, StatBreakdown>,
        inputs: CombatInputs,
        ruleset: CombatRulesetSnapshot,
    ): List<ProbabilityResult> = CombatProbabilityEngine.rawAttackerRatings(breakdown, inputs, ruleset)

    fun pvpMatchup(
        build: CharacterBuild,
        breakdown: Map<String, StatBreakdown>,
        opponent: OpponentProfile?,
        inputs: CombatInputs,
        ruleset: CombatRulesetSnapshot,
    ): PvpMatchupResult = PvpMatchupSimulator.simulate(build.id, breakdown, opponent, inputs, ruleset)

    fun damageSimulation(
        breakdown: Map<String, StatBreakdown>,
        opponent: OpponentProfile,
        inputs: CombatInputs,
        skills: List<DamageSkillDefinition>,
        ruleset: CombatRulesetSnapshot,
        damageConfig: DamageSimulationConfig = DamageSimulationConfig(),
    ): DamageSimulationResult = DamageSimulator.simulate(breakdown, opponent, inputs, skills, ruleset, damageConfig)

    fun optimizeRatingExchanges(
        breakdown: Map<String, StatBreakdown>,
        opponent: OpponentProfile,
        inputs: CombatInputs,
        ruleset: CombatRulesetSnapshot,
        perPoint: List<PerPointBonus>,
        amount: Int = 100,
    ): List<RatingExchangeResult> = BuildOptimizer.suggestSpecExchanges(
        breakdown,
        opponent,
        inputs,
        ruleset,
        perPoint,
        amount,
    )

    fun compareRulesets(
        leftId: String,
        rightId: String,
        custom: List<CombatRulesetSnapshot>,
    ): List<RulesetDiffRow> = RulesetPatchComparer.compare(leftId, rightId, custom)
}