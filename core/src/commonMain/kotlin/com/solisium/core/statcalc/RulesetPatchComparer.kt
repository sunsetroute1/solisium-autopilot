package com.solisium.core.statcalc

object RulesetPatchComparer {
    fun compare(
        leftId: String,
        rightId: String,
        custom: List<CombatRulesetSnapshot>,
    ): List<RulesetDiffRow> {
        val left = CombatRulesetRegistry.resolve(leftId, custom)
        val right = CombatRulesetRegistry.resolve(rightId, custom)
        if (left.id == right.id) {
            return listOf(RulesetDiffRow("ruleset", left.id, right.id))
        }
        fun cap(field: String, l: GapCap, r: GapCap): RulesetDiffRow? =
            if (l == r) null else RulesetDiffRow(field, "${l.min}..${l.max}", "${r.min}..${r.max}")
        return listOfNotNull(
            if (left.gameVersion != right.gameVersion) RulesetDiffRow("gameVersion", left.gameVersion, right.gameVersion) else null,
            if (left.patchId != right.patchId) RulesetDiffRow("patchId", left.patchId, right.patchId) else null,
            if (left.status != right.status) RulesetDiffRow("status", left.status.label, right.status.label) else null,
            cap("openWorld.hit", left.openWorldHitCap, right.openWorldHitCap),
            cap("battlegrounds.hit", left.battlegroundsHitCap, right.battlegroundsHitCap),
            cap("arena.hit", left.arenaHitCap, right.arenaHitCap),
        )
    }
}