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
        thresholds: List<AttributeThreshold>,
        perPoint: List<PerPointBonus>,
    ): Map<String, StatBreakdown> = StatAggregationEngine.aggregate(build, thresholds, perPoint)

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
        inputs: CombatInputs,
        skills: List<DamageSkillDefinition>,
        ruleset: CombatRulesetSnapshot,
    ): DamageSimulationResult = DamageSimulator.simulate(breakdown, inputs, skills, ruleset)

    fun optimizeStatInvestments(
        breakdown: Map<String, StatBreakdown>,
        opponent: OpponentProfile,
        inputs: CombatInputs,
        ruleset: CombatRulesetSnapshot,
        increments: List<Int> = listOf(50, 100),
    ): List<StatExchangeSuggestion> = BuildOptimizer.suggestAttributeIncrements(
        breakdown,
        opponent,
        inputs,
        ruleset,
        increments,
    )

    fun compareRulesets(
        leftId: String,
        rightId: String,
        custom: List<CombatRulesetSnapshot>,
    ): List<RulesetDiffRow> = RulesetPatchComparer.compare(leftId, rightId, custom)
}