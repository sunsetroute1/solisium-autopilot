package com.solisium.desktop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import com.solisium.core.statcalc.DamageSimulationConfig
import com.solisium.core.statcalc.DamageType
import com.solisium.core.statcalc.DummyTesting
import com.solisium.core.statcalc.FormulaStatus
import com.solisium.core.statcalc.FormulaStatusLabels
import com.solisium.core.statcalc.PvpOpponentContext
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

private val EngineMono = MonoStyle.copy(color = Palette.Text)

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
    Text(
        "Weapons (data only): ${WeaponCatalog.all().joinToString { it.label }}",
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextMuted,
    )
    Text(
        "Enter each skill's base damage, coefficient, hit count, weapon, and damage type. Output uses probability engine + configurable crit/heavy damage multipliers.",
        style = MaterialTheme.typography.bodySmall,
        color = Palette.Unverified,
    )
    Spacer(Modifier.height(Spacing.sm))
    DamageBonusConfigCard(state.damageSimulation, model)
    Spacer(Modifier.height(Spacing.sm))
    ActionButton("Add skill row", { model.addEmptyDamageSkill() })
    state.damageSkills.forEach { skill ->
        Spacer(Modifier.height(Spacing.sm))
        DamageSkillEditorCard(skill, model)
    }
    val sim = remember(breakdown, opponent, inputs, ruleset, state.damageSkills, state.damageSimulation) {
        CombatAnalysisEngine.damageSimulation(
            breakdown,
            opponent,
            inputs,
            state.damageSkills,
            ruleset,
            state.damageSimulation,
        )
    }
    if (sim.defenderRequired) {
        Banner("Unknown defender — showing raw skill inputs only. Set Known defender or Scenario on Combat probability tab.")
    }
    Spacer(Modifier.height(Spacing.sm))
    sim.lines.forEach { line ->
        val dmg = line.expectedDamagePerCast?.let { "%.0f".format(it) } ?: "raw inputs only"
        Text("${line.skillName}: $dmg (experimental)", style = MaterialTheme.typography.bodyMedium, color = Palette.Text)
        line.steps.forEach {
            Text("  $it", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        }
    }
    sim.totalExpectedPerRotation?.let {
        Text("Rotation total: ${"%.0f".format(it)} (experimental)", fontWeight = FontWeight.SemiBold, color = Palette.Text)
    }
}

@Composable
private fun DamageBonusConfigCard(config: DamageSimulationConfig, model: AppModel) {
    Card(Modifier.fillMaxWidth()) {
        Text("Crit / heavy damage multipliers", fontWeight = FontWeight.SemiBold, color = Palette.Text)
        Text(
            "Defaults from sheet criticalDamage / heavyAttackDamage when defender resist stats are known. Override below (percentage points).",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextMuted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Column(Modifier.weight(1f)) {
                Text("Crit dealt % override", style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted)
                StatCalcNumberField(
                    value = config.critDamageDealtPct,
                    onValueChange = { v -> model.updateDamageSimulation { it.copy(critDamageDealtPct = v) } },
                    unknownAllowed = true,
                )
            }
            Column(Modifier.weight(1f)) {
                Text("Crit resist % override", style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted)
                StatCalcNumberField(
                    value = config.critDamageResistPct,
                    onValueChange = { v -> model.updateDamageSimulation { it.copy(critDamageResistPct = v) } },
                    unknownAllowed = true,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Column(Modifier.weight(1f)) {
                Text("Heavy dealt % override", style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted)
                StatCalcNumberField(
                    value = config.heavyDamageDealtPct,
                    onValueChange = { v -> model.updateDamageSimulation { it.copy(heavyDamageDealtPct = v) } },
                    unknownAllowed = true,
                )
            }
            Column(Modifier.weight(1f)) {
                Text("Heavy resist % override", style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted)
                StatCalcNumberField(
                    value = config.heavyDamageResistPct,
                    onValueChange = { v -> model.updateDamageSimulation { it.copy(heavyDamageResistPct = v) } },
                    unknownAllowed = true,
                )
            }
        }
    }
}

@Composable
private fun DamageSkillEditorCard(skill: DamageSkillDefinition, model: AppModel) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(skill.id.take(12), style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted)
            ActionButton("Remove", { model.removeDamageSkill(skill.id) })
        }
        var name by remember(skill.id, skill.name) { mutableStateOf(skill.name) }
        Text("Name", style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted)
        androidx.compose.foundation.text.BasicTextField(
            value = name,
            onValueChange = { name = it; model.updateDamageSkill(skill.id) { s -> s.copy(name = it) } },
            textStyle = EngineMono,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Column(Modifier.weight(1f)) {
                Text("Base damage", style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted)
                StatCalcNumberField(
                    value = skill.baseDamage,
                    onValueChange = { v -> model.updateDamageSkill(skill.id) { s -> s.copy(baseDamage = v ?: 0.0) } },
                )
            }
            Column(Modifier.weight(1f)) {
                Text("Coefficient", style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted)
                StatCalcNumberField(
                    value = skill.coefficient,
                    onValueChange = { v -> model.updateDamageSkill(skill.id) { s -> s.copy(coefficient = v ?: 1.0) } },
                )
            }
            Column(Modifier.width(72.dp)) {
                Text("Hit count", style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted)
                StatCalcNumberField(
                    value = skill.hitCount.toDouble(),
                    onValueChange = { v ->
                        model.updateDamageSkill(skill.id) { s -> s.copy(hitCount = (v ?: 1.0).toInt().coerceAtLeast(1)) }
                    },
                )
            }
        }
        Text("Weapon", style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            WeaponFamily.entries.forEach { w ->
                ActionButton(
                    w.label.take(10),
                    { model.updateDamageSkill(skill.id) { s -> s.copy(weapon = w.label) } },
                    primary = skill.weapon == w.label,
                )
            }
        }
        Text("Damage type", style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            DamageType.entries.forEach { t ->
                ActionButton(
                    t.name,
                    { model.updateDamageSkill(skill.id) { s -> s.copy(damageType = t) } },
                    primary = skill.damageType == t,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ActionButton(
                if (skill.critEligible) "Crit eligible ✓" else "Crit eligible",
                { model.updateDamageSkill(skill.id) { s -> s.copy(critEligible = !s.critEligible) } },
                primary = skill.critEligible,
            )
            ActionButton(
                if (skill.heavyEligible) "Heavy eligible ✓" else "Heavy eligible",
                { model.updateDamageSkill(skill.id) { s -> s.copy(heavyEligible = !s.heavyEligible) } },
                primary = skill.heavyEligible,
            )
        }
        Text(FormulaStatusLabels.badgeText(skill.confidence), style = MaterialTheme.typography.bodySmall, color = Palette.Unverified)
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
    if (matchup.attackerOnly) {
        Text(
            "Unknown defender — offensive ratings from sheet/equipment:",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.Unverified,
        )
        matchup.probabilities.forEach { row ->
            RawOffenseRow(row, onSelect)
        }
    } else {
        matchup.probabilities.take(12).forEach { row ->
            Row(Modifier.fillMaxWidth().clickable { onSelect(row) }.padding(vertical = 4.dp)) {
                ProvenanceLine(row)
            }
        }
    }
}

@Composable
private fun RawOffenseRow(row: ProbabilityResult, onSelect: (ProbabilityResult) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onSelect(row) }.padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.label, color = Palette.Text, fontWeight = FontWeight.Medium)
            row.offense?.let {
                Text("Rating: ${"%.1f".format(it)}", style = EngineMono)
            } ?: Text("Rating: —", style = EngineMono, color = Palette.TextMuted)
        }
        Text("sheet only", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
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
    Text(
        "Spec rating exchanges vs same opponent — no overall combat score.",
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextMuted,
    )
    suggestions.forEach { s ->
        Text(s.label, fontWeight = FontWeight.Medium, color = Palette.Text)
        Text(
            "Your hit ${"%.3f".format(s.hitChanceBefore)}→${"%.3f".format(s.hitChanceAfter)} · " +
                "crit ${"%.3f".format(s.critChanceBefore)}→${"%.3f".format(s.critChanceAfter)} · " +
                "heavy ${"%.3f".format(s.heavyChanceBefore)}→${"%.3f".format(s.heavyChanceAfter)}",
            style = EngineMono,
        )
        s.opponentCritVsYouBefore?.let { before ->
            val after = s.opponentCritVsYouAfter ?: before
            Text(
                "Opponent crit vs you: ${"%.3f".format(before)}→${"%.3f".format(after)} · " +
                    "glance ${"%.3f".format(s.glanceVsYouBefore)}→${"%.3f".format(s.glanceVsYouAfter)}",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Text,
            )
        }
        Text(s.note, style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        if (s.estimated) Text("Estimated mapping", style = MaterialTheme.typography.bodySmall, color = Palette.Derived)
        Spacer(Modifier.height(Spacing.xs))
    }
}

@Composable
fun StatCalcCombatHistoryPanel(state: StatCalcSavedState) {
    SectionHeader("Combat history")
    Text("Dummy sessions (measured)", fontWeight = FontWeight.SemiBold, color = Palette.Text)
    state.dummySessions.takeLast(15).reversed().forEach { s ->
        val m = DummyTesting.analyze(s)
        Text(
            "${s.id.take(8)}… build=${s.buildId} DPS=${m.dps?.let { "%.0f".format(it) } ?: "?"}",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.Text,
        )
    }
    Spacer(Modifier.height(Spacing.sm))
    Text("PvP observations (manual)", fontWeight = FontWeight.SemiBold, color = Palette.Text)
    state.pvpObservations.takeLast(15).reversed().forEach { o ->
        Text(
            "${o.label}: ${o.hits}/${o.attempts} hits · ${o.criticalHits} crits",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.Text,
        )
    }
    Spacer(Modifier.height(Spacing.sm))
    Text("Context snapshots", fontWeight = FontWeight.SemiBold, color = Palette.Text)
    state.combatHistory.takeLast(10).reversed().forEach { entry ->
        Text("${entry.recordedAt} · ${entry.label}", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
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
        Text(d.field, fontWeight = FontWeight.Medium, color = Palette.Text)
        Text("Previous formula: ${d.previousFormula}", style = MaterialTheme.typography.bodySmall, color = Palette.Text)
        Text("New formula: ${d.newFormula}", style = MaterialTheme.typography.bodySmall, color = Palette.Text)
        Text("Previous output: ${d.previousOutput}", style = EngineMono)
        Text("New output: ${d.newOutput}", style = EngineMono)
        Text("Difference: ${d.difference}", style = MaterialTheme.typography.bodySmall, color = Palette.Text)
        Text("Source: ${d.source}", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        Text("Verification: ${d.verificationStatus}", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        Spacer(Modifier.height(Spacing.sm))
    }
}

@Composable
fun StatCalcDataExchangePanel(state: StatCalcSavedState, build: CharacterBuild, breakdown: Map<String, StatBreakdown>) {
    SectionHeader("Import / export")
    val buildJson = remember(build) { CombatDataExchange.exportBuild(build) }
    val statsCsv = remember(breakdown) { CombatDataExchange.exportStatsCsv(breakdown) }
    val dummies = remember(state.dummySessions) { CombatDataExchange.exportDummySessions(state.dummySessions) }
    val pvp = remember(state.pvpObservations) { CombatDataExchange.exportPvpObservations(state.pvpObservations) }
    Text("Build JSON:", fontWeight = FontWeight.SemiBold, color = Palette.Text)
    Text(buildJson.take(400), style = EngineMono)
    Text("Stats CSV (first lines):", fontWeight = FontWeight.SemiBold, color = Palette.Text)
    Text(statsCsv.lines().take(6).joinToString("\n"), style = EngineMono)
    Text(
        "Dummy / PvP JSON export lengths: ${dummies.length} / ${pvp.length}",
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextMuted,
    )
}

@Composable
fun ProbabilityDetailCard(row: ProbabilityResult?) {
    row ?: return
    val formula = StatCalcFormulaConfig.formulas.find { it.id == row.formulaId }
    Card(Modifier.fillMaxWidth().padding(vertical = Spacing.sm)) {
        Text("Detail: ${row.label}", fontWeight = FontWeight.SemiBold, color = Palette.Text)
        Text(
            "Inputs: offense=${row.offense} defense=${row.defense}",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.Text,
        )
        Text("Formula: ${row.formulaId}", style = MaterialTheme.typography.bodySmall, color = Palette.Text)
        formula?.let { Text(it.equation, style = EngineMono) }
        Text("Ruleset: ${row.rulesetId}", style = MaterialTheme.typography.bodySmall, color = Palette.Text)
        Text("Confidence: ${FormulaStatusLabels.badgeText(row.confidence)}", style = MaterialTheme.typography.bodySmall, color = Palette.Text)
        Text("Source: ${formula?.source ?: "—"}", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        row.computationSteps.forEach {
            Text("· $it", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        }
    }
}

@Composable
private fun ProvenanceLine(row: ProbabilityResult) {
    val c = row.chance?.let { "${"%.2f".format(it * 100)}%" } ?: "—"
    Text("${row.label}: $c · ${row.formulaId} · ${row.rulesetId}", style = MaterialTheme.typography.bodySmall, color = Palette.Text)
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Palette.Text)
    Spacer(Modifier.height(Spacing.xs))
}

@Composable
private fun Banner(text: String) {
    Text(text, modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.sm), style = MaterialTheme.typography.bodySmall, color = Palette.Unverified)
}