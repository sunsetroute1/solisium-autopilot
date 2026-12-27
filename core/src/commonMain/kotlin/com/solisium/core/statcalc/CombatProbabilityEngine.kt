package com.solisium.core.statcalc

/**
 * Combat probability engine — formulas live here and in [CombatFormulas], not in UI code.
 */
object CombatProbabilityEngine {
    fun hitVsEvasion(hit: Double, evasion: Double, mode: CombatMode): Double =
        CombatFormulas.hitChance(hit, evasion, CombatFormulas.capsFor(mode, CombatFormulas.PairKind.Hit))

    fun critVsEndurance(crit: Double, endurance: Double, mode: CombatMode): Double =
        CombatFormulas.critChance(crit, endurance, CombatFormulas.capsFor(mode, CombatFormulas.PairKind.Crit))

    fun heavyVsHae(heavy: Double, hae: Double, mode: CombatMode): Double =
        CombatFormulas.heavyAttackChance(heavy, hae, CombatFormulas.capsFor(mode, CombatFormulas.PairKind.Heavy))

    fun collisionVsResist(chance: Double, resist: Double, base: Double, mode: CombatMode): Double =
        CombatFormulas.ccLandChance(
            chance,
            resist,
            base,
            CombatFormulas.capsFor(mode, CombatFormulas.PairKind.Cc),
        )

    fun stunVsResist(chance: Double, resist: Double, base: Double, mode: CombatMode): Double =
        collisionVsResist(chance, resist, base, mode)

    fun evaluate(
        breakdown: Map<String, StatBreakdown>,
        opponent: OpponentProfile,
        inputs: CombatInputs,
        ruleset: CombatRulesetSnapshot = CombatRulesetRegistry.defaultRuleset(),
    ): List<ProbabilityResult> = CombatEvaluator.evaluateCombat(breakdown, opponent, inputs, ruleset)

    fun rawAttackerRatings(
        breakdown: Map<String, StatBreakdown>,
        inputs: CombatInputs,
        ruleset: CombatRulesetSnapshot = CombatRulesetRegistry.defaultRuleset(),
    ): List<ProbabilityResult> = CombatEvaluator.rawAttackerRatings(breakdown, inputs, ruleset)
}