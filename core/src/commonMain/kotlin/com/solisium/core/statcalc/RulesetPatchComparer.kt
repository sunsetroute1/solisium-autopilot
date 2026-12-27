package com.solisium.core.statcalc

object RulesetPatchComparer {
    fun compare(
        leftId: String,
        rightId: String,
        custom: List<CombatRulesetSnapshot>,
        sampleHit: Double = 1798.9,
        sampleEvasion: Double = 1200.0,
        mode: CombatMode = CombatMode.Arena,
    ): List<RulesetDiffRow> {
        val left = CombatRulesetRegistry.resolve(leftId, custom)
        val right = CombatRulesetRegistry.resolve(rightId, custom)
        if (left.id == right.id) {
            return listOf(
                RulesetDiffRow(
                    field = "ruleset",
                    previousFormula = left.id,
                    newFormula = right.id,
                    previousOutput = "—",
                    newOutput = "—",
                    difference = "Select two different rulesets to compare.",
                    source = "—",
                    verificationStatus = left.status.label,
                ),
            )
        }
        val formulaHit = StatCalcFormulaConfig.formulas.find { it.id == "hit-vs-evasion" }
        val eq = formulaHit?.equation ?: "advantage / (advantage + k)"
        val capL = CombatFormulas.capsFor(mode, CombatFormulas.PairKind.Hit, left)
        val capR = CombatFormulas.capsFor(mode, CombatFormulas.PairKind.Hit, right)
        val outL = CombatFormulas.hitChance(sampleHit, sampleEvasion, capL, left.hitCurveK)
        val outR = CombatFormulas.hitChance(sampleHit, sampleEvasion, capR, right.hitCurveK)
        val rows = mutableListOf(
            RulesetDiffRow(
                field = "arena.hitCap.max (example)",
                previousFormula = "Gap cap ${left.battlegroundsHitCap.max}/${left.arenaHitCap.max}",
                newFormula = "Gap cap ${right.battlegroundsHitCap.max}/${right.arenaHitCap.max}",
                previousOutput = "${"%.4f".format(outL)} hit @ hit=$sampleHit eva=$sampleEvasion",
                newOutput = "${"%.4f".format(outR)} hit @ hit=$sampleHit eva=$sampleEvasion",
                difference = "${"%.4f".format(outR - outL)} Δ hit chance",
                source = formulaHit?.source ?: "Community",
                verificationStatus = "${left.status.label} → ${right.status.label}",
            ),
            RulesetDiffRow(
                field = "hit-vs-evasion equation",
                previousFormula = eq,
                newFormula = eq,
                previousOutput = "k=${left.hitCurveK}",
                newOutput = "k=${right.hitCurveK}",
                difference = if (left.hitCurveK == right.hitCurveK) "unchanged" else "curve k differs",
                source = formulaHit?.source ?: "",
                verificationStatus = formulaHit?.status?.let { FormulaStatusLabels.badgeText(it) } ?: "Unknown",
            ),
            RulesetDiffRow(
                field = "diminishing CC curve",
                previousFormula = "base × k/(k+x)",
                newFormula = "base × k/(k+x)",
                previousOutput = "ccK=${left.ccCurveK}",
                newOutput = "ccK=${right.ccCurveK}",
                difference = if (left.ccCurveK == right.ccCurveK) "unchanged" else "cc k differs",
                source = "stun-vs-resist / collision-vs-resist records",
                verificationStatus = FormulaStatus.Community.name,
            ),
        )
        if (left.sdbDenominator != right.sdbDenominator) {
            rows += RulesetDiffRow(
                field = "SDB denominator",
                previousFormula = "sdb/(sdb+denom)",
                newFormula = "sdb/(sdb+denom)",
                previousOutput = left.sdbDenominator.toString(),
                newOutput = right.sdbDenominator.toString(),
                difference = "${right.sdbDenominator - left.sdbDenominator}",
                source = "skill-damage-boost formula",
                verificationStatus = FormulaStatus.Estimated.name,
            )
        }
        return rows
    }
}