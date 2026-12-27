package com.solisium.desktop

import com.solisium.desktop.StatCalcTab.*

/** Hover / inline help for the combat calculator — no unverified numbers stated as facts. */
object StatCalcCalculatorTips {
    fun forTab(tab: StatCalcTab): String = when (tab) {
        CharacterStats ->
            "Review imported sheet totals and contribution breakdown. These are character statistics, not live combat outcomes."
        Equipment ->
            "Edit equipment rows and attributes; milestone tables are reference configuration, not extra sheet stats unless you changed aggregation mode."
        DummyTesting ->
            "Record measured dummy sessions only. DPS here comes from your session inputs, not from probability formulas."
        PvpProbability ->
            "Choose defender context first: Unknown shows your offensive ratings only. Known defender or Scenario runs labeled formulas against defender stats."
        OpponentProfiles ->
            "Edit defender stats for scenarios. Illustrative profiles are hypothetical, not observed opponents."
        DamageSimulator ->
            "Enter skill damage yourself (experimental). Expected values use probability formulas plus optional crit/heavy damage % when sourced."
        PvpMatchups ->
            "Side-by-side matchup view. With Unknown defender you will see sheet ratings, not hit/crit percentages."
        BuildOptimizer ->
            "Compares spec rating swaps vs the same opponent. Suggestions are formula-based — not a combat score or guarantee."
        BuildComparison ->
            "Diff two saved builds with the active opponent and combat inputs."
        CombatHistory ->
            "Lists saved dummy runs, manual PvP observations, and context snapshots — not live log import."
        Formulas ->
            "Reference equations with confidence labels. Community and estimated rows are not official guarantees."
        PatchRuleset ->
            "Switch ruleset snapshots to see how documented cap and curve constants change sample outputs."
    }

    const val RESET_DEFAULTS =
        "Resets calculator JSON to bundled defaults. This does not change your Home sheet name."

    const val BUILD_SELECTOR =
        "Pick which saved build drives totals. Example Predator sheet uses stats from the import, labeled with your Home name when set."

    const val DEFENDER_UNKNOWN =
        "No defender stats: offensive ratings only. You cannot interpret these as hit chance without a defender."

    const val DEFENDER_KNOWN =
        "Uses defender stats you entered. Results are formula predictions, not measured PvP."

    const val DEFENDER_SCENARIO =
        "Uses an illustrative opponent profile. Treat probabilities as hypothetical."
}