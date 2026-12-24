package com.solisium.desktop.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.solisium.core.statcalc.AnalysisKind
import com.solisium.core.statcalc.CombatAnalysisEngine
import com.solisium.core.statcalc.CombatDataExchange
import com.solisium.core.statcalc.CombatRulesetRegistry
import com.solisium.core.statcalc.DamageSimulator
import com.solisium.core.statcalc.FormulaStatusLabels
import com.solisium.core.statcalc.PvpOpponentContext
import com.solisium.core.statcalc.StatAggregationEngine
import com.solisium.core.statcalc.StatBreakdown
import com.solisium.core.statcalc.StatCalcSavedState
import com.solisium.core.statcalc.CharacterBuild
import com.solisium.core.statcalc.CombatInputs
import com.solisium.core.statcalc.CombatRulesetSnapshot
import com.solisium.core.statcalc.OpponentProfile
import com.solisium.desktop.AppModel
import com.solisium.desktop.theme.MonoStyle
import com.solisium.desktop.theme.Palette
import com.solisium.desktop.theme.Spacing
import com.solisium.core.statcalc.FormulaStatus

@Composable
fun StatCalcRulesetBanner(ruleset: CombatRulesetSnapshot) {
    Banner(
        "Ruleset ${ruleset.id} · ${ruleset.gameVersion} · ${ruleset.status.label}. " +
            "Guild/Siege use Open World caps until verified.",
    )
}

@Composable
fun StatCalcDamageSimulatorPanel(
    breakdown: Map<String, StatBreakdown>,
    inputs: CombatInputs,
    ruleset: CombatRulesetSnapshot,
) {
    val sim = remember(breakdown, inputs, ruleset) {
        DamageSimulator.simulate(breakdown, inputs, DamageSimulator.defaultSkillStubs(), ruleset)
    }
    SectionHeader("Damage simulator (experimental)")
    Text(
        "Separate from combat probability and dummy testing. Skill coefficients are stubs.",
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextFaint,
    )
    Spacer(Modifier.height(Spacing.sm))
    sim.lines.forEach { line ->
        Text(
            "${line.skillName}: ${"%.0f".format(line.expectedDamagePerCast)} expected/cast " +
                "(${FormulaStatusLabels.badgeText(line.confidence)})",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    Spacer(Modifier.height(Spacing.sm))
    Text("Rotation total: ${"%.0f".format(sim.totalExpectedPerRotation)}", fontWeight = FontWeight.SemiBold)
}

@Composable
fun StatCalcPvpMatchupsPanel(
    build: CharacterBuild,
    breakdown: Map<String, StatBreakdown>,
    opponent: OpponentProfile,
    inputs: CombatInputs,
    ruleset: CombatRulesetSnapshot,
) {
    val matchup = remember(build.id, breakdown, opponent, inputs, ruleset) {
        CombatAnalysisEngine.pvpMatchup(build, breakdown, opponent, inputs, ruleset)
    }
    SectionHeader("PvP matchup")
    Text(
        if (matchup.attackerOnly) {
            "Unknown defender — attacker ratings only; no fabricated probabilities."
        } else {
            "Defender: ${opponent.name} · context ${inputs.opponentContext.name}"
        },
        color = Palette.Unverified,
        style = MaterialTheme.typography.bodySmall,
    )
    matchup.probabilities.take(6).forEach { row ->
        ProvenanceLine(row.label, row.chance, row.rulesetId, row.formulaId, row.analysisKind.name)
    }
}

@Composable
fun StatCalcBuildOptimizerPanel(
    breakdown: Map<String, StatBreakdown>,
    opponent: OpponentProfile,
    inputs: CombatInputs,
    ruleset: CombatRulesetSnapshot,
) {
    val suggestions = remember(breakdown, opponent, inputs, ruleset) {
        CombatAnalysisEngine.optimizeStatInvestments(breakdown, opponent, inputs, ruleset)
    }
    SectionHeader("Build optimizer")
    Text("Incremental attribute swaps — no overall combat score.", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
    suggestions.take(12).forEach { s ->
        Text(
            "+${s.increment} ${s.attribute.name}: Δhit ${"%.4f".format(s.meleeHitDelta)} " +
                "Δcrit ${"%.4f".format(s.meleeCritDelta)}",
            style = MonoStyle,
        )
    }
}

@Composable
fun StatCalcCombatHistoryPanel(state: StatCalcSavedState, model: AppModel) {
    SectionHeader("Combat history")
    Text("Snapshots of calculator context (not dummy or PvP observation data).", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
    Spacer(Modifier.height(Spacing.sm))
    ActionButton("Record current snapshot", { model.recordCombatHistorySnapshot() })
    state.combatHistory.takeLast(20).reversed().forEach { entry ->
        Text("${entry.recordedAt} · ${entry.label} · ${entry.rulesetId}", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun StatCalcPatchRulesetPanel(state: StatCalcSavedState, model: AppModel) {
    val all = remember(state.customRulesets) { CombatRulesetRegistry.allRulesets(state.customRulesets) }
    SectionHeader("Patch & ruleset history")
    all.forEach { rs ->
        ActionButton(
            "${rs.id} (${rs.status.label})",
            { model.setActiveRuleset(rs.id) },
            primary = rs.id == state.activeRulesetId,
        )
    }
    Spacer(Modifier.height(Spacing.md))
    val diffs = remember(state.activeRulesetId) {
        CombatAnalysisEngine.compareRulesets(
            CombatRulesetRegistry.DEFAULT_ID,
            state.activeRulesetId,
            state.customRulesets,
        )
    }
    if (diffs.isNotEmpty()) {
        Text("Diff vs ${CombatRulesetRegistry.DEFAULT_ID}:", fontWeight = FontWeight.SemiBold)
        diffs.forEach { d ->
            Text("${d.field}: ${d.leftValue} → ${d.rightValue}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun StatCalcDataExchangePanel(state: StatCalcSavedState, build: CharacterBuild, breakdown: Map<String, StatBreakdown>) {
    SectionHeader("Import / export")
    val buildJson = remember(build) { CombatDataExchange.exportBuildJson(build) }
    val statsCsv = remember(breakdown) { CombatDataExchange.exportStatsCsv(breakdown) }
    Text("Build JSON (copy):", fontWeight = FontWeight.SemiBold)
    Text(buildJson, style = MonoStyle, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(Spacing.sm))
    Text("Stats CSV preview:", fontWeight = FontWeight.SemiBold)
    Text(statsCsv.lines().take(8).joinToString("\n"), style = MonoStyle)
}

@Composable
private fun ProvenanceLine(
    label: String,
    chance: Double?,
    rulesetId: String?,
    formulaId: String,
    kind: String,
) {
    val c = chance?.let { "${"%.2f".format(it * 100)}%" } ?: "—"
    Text("$label: $c · $kind · $formulaId · $rulesetId", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(Spacing.xs))
}

@Composable
private fun Banner(text: String) {
    Text(
        text,
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.sm),
        style = MaterialTheme.typography.bodySmall,
        color = Palette.Unverified,
    )
}