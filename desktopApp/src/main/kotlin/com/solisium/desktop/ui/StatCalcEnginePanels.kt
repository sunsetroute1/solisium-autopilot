package com.solisium.desktop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.solisium.core.statcalc.CombatAnalysisEngine
import com.solisium.core.statcalc.CombatDataExchange
import com.solisium.core.statcalc.CombatRulesetRegistry
import com.solisium.core.statcalc.DamageSkillDefinition
import com.solisium.core.statcalc.DummyTesting
import com.solisium.core.statcalc.FormulaStatus
import com.solisium.core.statcalc.FormulaStatusLabels
import com.solisium.core.statcalc.ProbabilityResult
import com.solisium.core.statcalc.StatCalcFormulaConfig
import com.solisium.core.statcalc.StatBreakdown
import com.solisium.core.statcalc.StatCalcSavedState
import com.solisium.core.statcalc.CharacterBuild
import com.solisium.core.statcalc.CombatInputs
import com.solisium.core.statcalc.CombatRulesetSnapshot
import com.solisium.core.statcalc.OpponentProfile
import com.solisium.core.statcalc.WeaponCatalog
import com.solisium.core.statcalc.WeaponFamily
import com.solisium.desktop.AppModel
import com.solisium.desktop.theme.MonoStyle
import com.solisium.desktop.theme.Palette
import com.solisium.desktop.theme.Spacing

@Composable
fun StatCalcRulesetBanner(ruleset: CombatRulesetSnapshot) {
    Banner(
        "Ruleset ${ruleset.id} · k=${ruleset.hitCurveK} · SDB denom ${ruleset.sdbDenominator} · ${ruleset.status.label}",
    )
}

@Composable
fun StatCalcDamageSimulatorPanel(
    state: StatCalcSavedState,
    breakdown: Map<String, StatBreakdown>,
    opponent: OpponentProfile,
    inputs: CombatInputs,
    ruleset: CombatRulesetSnapshot,
    model: AppModel,
) {
    SectionHeader("Damage simulator (experimental)")
    Text("Weapons (data only): ${WeaponCatalog.all().joinToString { it.label }}", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
    Text("Configure skill base damage and coefficient below — not official values.", style = MaterialTheme.typography.bodySmall, color = Palette.Unverified)
  Spacer(Modifier.height(Spacing.sm))
  ActionButton("Add empty skill row", { model.addEmptyDamageSkill() })
  state.damageSkills.forEach { skill ->
    Text("${skill.name} · ${skill.weapon} · base=${skill.baseDamage} coeff=${skill.coefficient} (${FormulaStatusLabels.badgeText(skill.confidence)})", style = MonoStyle)
  }
  val sim = remember(breakdown, opponent, inputs, ruleset, state.damageSkills) {
    CombatAnalysisEngine.damageSimulation(breakdown, opponent, inputs, state.damageSkills, ruleset)
  }
    if (sim.defenderRequired) {
        Banner("Unknown defender — showing raw skill inputs only. Set Known defender or Scenario on Combat probability tab.")
    }
    sim.lines.forEach { line ->
        val dmg = line.expectedDamagePerCast?.let { "%.0f".format(it) } ?: "raw inputs only"
        Text("${line.skillName}: $dmg", style = MaterialTheme.typography.bodyMedium)
        line.steps.forEach { Text("  $it", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint) }
    }
    sim.totalExpectedPerRotation?.let {
        Text("Rotation total: ${"%.0f".format(it)}", fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun StatCalcPvpMatchupsPanel(
    build: CharacterBuild,
    breakdown: Map<String, StatBreakdown>,
    opponent: OpponentProfile,
    inputs: CombatInputs,
    ruleset: CombatRulesetSnapshot,
    onSelect: (ProbabilityResult) -> Unit,
) {
    val matchup = remember(build.id, breakdown, opponent, inputs, ruleset) {
        CombatAnalysisEngine.pvpMatchup(build, breakdown, opponent, inputs, ruleset)
    }
    SectionHeader("PvP matchups")
    matchup.probabilities.take(8).forEach { row ->
        Row(Modifier.fillMaxWidth().clickable { onSelect(row) }.padding(vertical = 4.dp)) {
            ProvenanceLine(row)
        }
    }
}

@Composable
fun StatCalcBuildOptimizerPanel(
    breakdown: Map<String, StatBreakdown>,
    opponent: OpponentProfile,
    inputs: CombatInputs,
    ruleset: CombatRulesetSnapshot,
    perPoint: List<com.solisium.core.statcalc.PerPointBonus>,
) {
    val suggestions = remember(breakdown, opponent, inputs, ruleset, perPoint) {
        CombatAnalysisEngine.optimizeRatingExchanges(breakdown, opponent, inputs, ruleset, perPoint)
    }
    SectionHeader("Build optimizer")
    Text("Spec rating exchanges vs same opponent — no overall combat score.", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
    suggestions.forEach { s ->
        Text(
            "${s.label}: hit ${"%.3f".format(s.hitChanceBefore)}→${"%.3f".format(s.hitChanceAfter)} " +
                "crit ${"%.3f".format(s.critChanceBefore)}→${"%.3f".format(s.critChanceAfter)}",
            style = MonoStyle,
        )
        if (s.estimated) Text("Estimated mapping", style = MaterialTheme.typography.bodySmall, color = Palette.Derived)
    }
}

@Composable
fun StatCalcCombatHistoryPanel(state: StatCalcSavedState) {
    SectionHeader("Combat history")
    Text("Dummy sessions (measured)", fontWeight = FontWeight.SemiBold)
    state.dummySessions.takeLast(15).reversed().forEach { s ->
        val m = DummyTesting.analyze(s)
        Text("${s.id.take(8)}… build=${s.buildId} DPS=${m.dps?.let { "%.0f".format(it) } ?: "?"}", style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(Spacing.sm))
    Text("PvP observations (manual)", fontWeight = FontWeight.SemiBold)
    state.pvpObservations.takeLast(15).reversed().forEach { o ->
        Text("${o.label}: ${o.hits}/${o.attempts} hits · ${o.criticalHits} crits", style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(Spacing.sm))
    Text("Context snapshots", fontWeight = FontWeight.SemiBold)
    state.combatHistory.takeLast(10).reversed().forEach { entry ->
        Text("${entry.recordedAt} · ${entry.label}", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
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
    val compareId = if (state.activeRulesetId == CombatRulesetRegistry.DEFAULT_ID) {
        CombatRulesetRegistry.PRE_412_ID
    } else {
        CombatRulesetRegistry.DEFAULT_ID
    }
    Spacer(Modifier.height(Spacing.md))
    val diffs = remember(state.activeRulesetId) {
        CombatAnalysisEngine.compareRulesets(compareId, state.activeRulesetId, state.customRulesets)
    }
    diffs.forEach { d ->
        Text(d.field, fontWeight = FontWeight.Medium)
        Text("Was: ${d.previousOutput} · Now: ${d.newOutput} · Δ ${d.difference}", style = MaterialTheme.typography.bodySmall)
        Text("${d.source} · ${d.verificationStatus}", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
    }
}

@Composable
fun StatCalcDataExchangePanel(state: StatCalcSavedState, build: CharacterBuild, breakdown: Map<String, StatBreakdown>) {
    SectionHeader("Import / export")
    val buildJson = remember(build) { CombatDataExchange.exportBuild(build) }
    val statsCsv = remember(breakdown) { CombatDataExchange.exportStatsCsv(breakdown) }
    val dummies = remember(state.dummySessions) { CombatDataExchange.exportDummySessions(state.dummySessions) }
    val pvp = remember(state.pvpObservations) { CombatDataExchange.exportPvpObservations(state.pvpObservations) }
    Text("Build JSON:", fontWeight = FontWeight.SemiBold)
    Text(buildJson.take(400), style = MonoStyle)
    Text("Stats CSV (first lines):", fontWeight = FontWeight.SemiBold)
    Text(statsCsv.lines().take(6).joinToString("\n"), style = MonoStyle)
    Text("Dummy / PvP JSON export lengths: ${dummies.length} / ${pvp.length}", style = MaterialTheme.typography.bodySmall)
}

@Composable
fun ProbabilityDetailCard(row: ProbabilityResult?) {
    row ?: return
    val formula = StatCalcFormulaConfig.formulas.find { it.id == row.formulaId }
    Card(Modifier.fillMaxWidth().padding(vertical = Spacing.sm)) {
        Text("Detail: ${row.label}", fontWeight = FontWeight.SemiBold)
        Text("Inputs: offense=${row.offense} defense=${row.defense}", style = MaterialTheme.typography.bodySmall)
        Text("Formula: ${row.formulaId}", style = MaterialTheme.typography.bodySmall)
        formula?.let { Text(it.equation, style = MonoStyle) }
        Text("Ruleset: ${row.rulesetId}", style = MaterialTheme.typography.bodySmall)
        Text("Confidence: ${FormulaStatusLabels.badgeText(row.confidence)}", style = MaterialTheme.typography.bodySmall)
        Text("Source: ${formula?.source ?: "—"}", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
        row.computationSteps.forEach { Text("· $it", style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun ProvenanceLine(row: ProbabilityResult) {
    val c = row.chance?.let { "${"%.2f".format(it * 100)}%" } ?: "—"
    Text("${row.label}: $c · ${row.formulaId} · ${row.rulesetId}", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(Spacing.xs))
}

@Composable
private fun Banner(text: String) {
    Text(text, modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.sm), style = MaterialTheme.typography.bodySmall, color = Palette.Unverified)
}