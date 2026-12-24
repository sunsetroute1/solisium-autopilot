package com.solisium.desktop.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.solisium.core.statcalc.AttributeId
import com.solisium.core.statcalc.BuildAggregator
import com.solisium.core.statcalc.BuildComparer
import com.solisium.core.statcalc.CharacterBuild
import com.solisium.core.statcalc.CombatEvaluator
import com.solisium.core.statcalc.CombatFormulas
import com.solisium.core.statcalc.CombatInputs
import com.solisium.core.statcalc.CombatMode
import com.solisium.core.statcalc.DamageType
import com.solisium.core.statcalc.Facing
import com.solisium.core.statcalc.FormulaStatus
import com.solisium.core.statcalc.FormulaStatusLabels
import com.solisium.core.statcalc.OpponentProfile
import com.solisium.core.statcalc.ProbabilityResult
import com.solisium.core.statcalc.SheetStatCatalog
import com.solisium.core.statcalc.StatCalcFormulaConfig
import com.solisium.core.statcalc.StatCalcPresets
import com.solisium.core.statcalc.StatCalcSavedState
import com.solisium.core.statcalc.StatCalcValidate
import com.solisium.desktop.AppModel
import com.solisium.desktop.StatCalcTab
import com.solisium.desktop.theme.MonoStyle
import com.solisium.desktop.theme.Palette
import com.solisium.desktop.theme.Spacing

@Composable
fun StatCalcScreen(model: AppModel) {
    val state = model.statCalcState
    val build = state.builds.find { it.id == state.activeBuildId } ?: state.builds.first()
    val compareBuild = state.builds.find { it.id == state.compareBuildId } ?: state.builds.getOrNull(1) ?: build
    val opponent = state.opponents.find { it.id == state.activeOpponentId } ?: state.opponents.first()
    val thresholds = StatCalcFormulaConfig.defaultThresholds
    val perPoint = StatCalcFormulaConfig.defaultPerPoint
    val breakdown = remember(build, thresholds, perPoint) {
        BuildAggregator.aggregateBuild(build, thresholds, perPoint)
    }
    val compareBreakdown = remember(compareBuild, thresholds, perPoint) {
        BuildAggregator.aggregateBuild(compareBuild, thresholds, perPoint)
    }

    Column(Modifier.fillMaxSize()) {
        PageHeader(
            title = "Combat calculator",
            subtitle = "Global/NA · Update 4.25 · ${StatCalcFormulaConfig.FORMULA_CONFIG_VERSION} — community and estimated formulas are labeled, not stated as official fact.",
            trailing = {
                ActionButton("Reset defaults", { model.resetStatCalcDefaults() })
            },
        )
        Column(Modifier.padding(horizontal = Spacing.xxl)) {
            StatCalcSelectors(model, state)
            Spacer(Modifier.height(Spacing.md))
            if (build.isExample) {
                Banner(build.exampleNote)
                Spacer(Modifier.height(Spacing.sm))
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                StatCalcTab.entries.forEach { tab ->
                    ActionButton(
                        tab.label,
                        { model.selectStatCalcTab(tab) },
                        primary = model.statCalcTab == tab,
                    )
                }
            }
            Spacer(Modifier.height(Spacing.lg))
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            when (model.statCalcTab) {
                StatCalcTab.Overview -> {
                    item { SheetOverview(build, breakdown, state.combat, opponent) }
                    item { PassiveToggles(model, build) }
                }
                StatCalcTab.Combat -> {
                    item { CombatControls(model, state.combat) }
                    item { CombatResults(breakdown, opponent, state.combat) }
                    item { AllTypeCombatSummary(breakdown, opponent, state.combat) }
                }
                StatCalcTab.Opponent -> {
                    item { OpponentEditor(model, opponent) }
                }
                StatCalcTab.Compare -> {
                    item { CompareSelectors(model, state) }
                    item {
                        ComparePanel(
                            left = build,
                            right = compareBuild,
                            leftBreak = breakdown,
                            rightBreak = compareBreakdown,
                            opponent = opponent,
                            inputs = state.combat,
                        )
                    }
                }
                StatCalcTab.Formulas -> {
                    items(StatCalcFormulaConfig.formulas) { formula ->
                        FormulaCard(formula)
                    }
                }
            }
            item { Spacer(Modifier.height(Spacing.xxl)) }
        }
    }
}

@Composable
private fun Banner(text: String) {
    Card(Modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.Unverified)
    }
}

@Composable
private fun StatCalcSelectors(model: AppModel, state: StatCalcSavedState) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Selector(
            label = "Build",
            options = state.builds.map { it.id to it.name },
            selected = state.activeBuildId,
            onSelect = { id -> model.updateStatCalc { it.copy(activeBuildId = id) } },
            modifier = Modifier.weight(1f),
        )
        Selector(
            label = "Opponent",
            options = state.opponents.map { it.id to it.name },
            selected = state.activeOpponentId,
            onSelect = { id -> model.updateStatCalc { it.copy(activeOpponentId = id) } },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun Selector(
    label: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier) {
        SectionLabel(label)
        Spacer(Modifier.height(Spacing.xs))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            options.forEach { (id, name) ->
                ActionButton(name, { onSelect(id) }, primary = id == selected)
            }
        }
    }
}

@Composable
private fun SheetOverview(
    build: CharacterBuild,
    breakdown: Map<String, com.solisium.core.statcalc.StatBreakdown>,
    combat: CombatInputs,
    opponent: OpponentProfile,
) {
    Card(Modifier.fillMaxWidth()) {
        Text(build.characterName, style = MaterialTheme.typography.titleMedium, color = Palette.Text)
        Text(
            "Sheet mode: totals are imported character-sheet values. Equipment is not invented.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextFaint,
        )
        Spacer(Modifier.height(Spacing.md))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            AttributeId.entries.forEach { attr ->
                val v = build.attributes[attr] ?: 0
                StatTile(attr.name.lowercase().replaceFirstChar { it.titlecase() }, v.toString())
            }
        }
        Spacer(Modifier.height(Spacing.md))
        val preview = CombatEvaluator.evaluateCombat(breakdown, opponent, combat.copy(damageType = DamageType.Melee))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            preview.filter { it.id in setOf("hit", "crit", "heavy") }.forEach { row ->
                StatTile(
                    row.label,
                    formatChance(row),
                    hint = if (row.estimated) "includes estimated stacking" else null,
                    accent = if (row.estimated) Palette.Derived else Palette.Text,
                )
            }
        }
        Spacer(Modifier.height(Spacing.sm))
        Text(
            "Melee crit vs ${opponent.name}: ${formatChance(preview.first { it.id == "crit" })}",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextMuted,
        )
    }
}

@Composable
private fun PassiveToggles(model: AppModel, build: CharacterBuild) {
    if (build.passives.isEmpty() && build.buffs.isEmpty()) return
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Optional passives / buffs")
        build.passives.forEach { passive ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                ActionButton(
                    if (passive.enabled) "On" else "Off",
                    {
                        model.updateStatCalc { st ->
                            st.copy(builds = st.builds.map { b ->
                                if (b.id != build.id) b
                                else b.copy(passives = b.passives.map { p ->
                                    if (p.id == passive.id) p.copy(enabled = !p.enabled) else p
                                })
                            })
                        }
                    },
                    primary = passive.enabled,
                )
                Spacer(Modifier.width(Spacing.sm))
                Column(Modifier.weight(1f)) {
                    Text(passive.label, color = Palette.Text)
                    if (passive.condition.isNotEmpty()) {
                        Text(passive.condition, style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
                    }
                }
            }
            Spacer(Modifier.height(Spacing.sm))
        }
    }
}

@Composable
private fun CombatControls(model: AppModel, combat: CombatInputs) {
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Combat scenario")
        Spacer(Modifier.height(Spacing.sm))
        EnumRow("Mode", CombatMode.entries.map { it to modeLabel(it) }, combat.mode) { picked ->
            model.updateStatCalc { it.copy(combat = combat.copy(mode = picked)) }
        }
        EnumRow("Damage type", DamageType.entries.map { it to it.name.lowercase().replaceFirstChar { c -> c.titlecase() } }, combat.damageType) { picked ->
            model.updateStatCalc { it.copy(combat = combat.copy(damageType = picked)) }
        }
        EnumRow("Facing", Facing.entries.map { it to it.name.lowercase().replaceFirstChar { c -> c.titlecase() } }, combat.facing) { picked ->
            model.updateStatCalc { it.copy(combat = combat.copy(facing = picked)) }
        }
        Spacer(Modifier.height(Spacing.sm))
        ToggleRow("Include PvP stat adds (estimated)", combat.includePvpStats) {
            model.updateStatCalc { it.copy(combat = combat.copy(includePvpStats = !combat.includePvpStats)) }
        }
        ToggleRow("Include boss stat adds (estimated)", combat.includeBossStats) {
            model.updateStatCalc { it.copy(combat = combat.copy(includeBossStats = !combat.includeBossStats)) }
        }
        ToggleRow("Include directional adds (estimated)", combat.includeDirectional) {
            model.updateStatCalc { it.copy(combat = combat.copy(includeDirectional = !combat.includeDirectional)) }
        }
        Spacer(Modifier.height(Spacing.sm))
        Text("Skill base CC chance: ${"%.0f".format(combat.skillBaseCcChance * 100)}%", color = Palette.TextMuted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun <T> EnumRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onPick: (T) -> Unit,
) {
    Column(Modifier.padding(vertical = Spacing.xs)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            options.forEach { (value, name) ->
                ActionButton(name, { onPick(value) }, primary = value == selected)
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, on: Boolean, onToggle: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ActionButton(if (on) "On" else "Off", onToggle, primary = on)
        Spacer(Modifier.width(Spacing.sm))
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.Text)
    }
}

@Composable
private fun CombatResults(
    breakdown: Map<String, com.solisium.core.statcalc.StatBreakdown>,
    opponent: OpponentProfile,
    combat: CombatInputs,
) {
    val results = remember(breakdown, opponent, combat) {
        CombatEvaluator.evaluateCombat(breakdown, opponent, combat)
    }
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Probabilities")
        results.forEach { row -> ProbabilityRow(row) }
    }
}

@Composable
private fun AllTypeCombatSummary(
    breakdown: Map<String, com.solisium.core.statcalc.StatBreakdown>,
    opponent: OpponentProfile,
    combat: CombatInputs,
) {
    val all = remember(breakdown, opponent, combat) {
        CombatEvaluator.allTypeCombat(breakdown, opponent, combat)
    }
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Hit / crit / heavy by damage type")
        DamageType.entries.forEach { type ->
            val rows = all[type] ?: emptyList()
            val hit = rows.find { it.id == "hit" }?.chance
            val crit = rows.find { it.id == "crit" }?.chance
            val heavy = rows.find { it.id == "heavy" }?.chance
            Text(
                "${type.name}: hit ${pct(hit)} · crit ${pct(crit)} · heavy ${pct(heavy)}",
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Text,
                modifier = Modifier.padding(vertical = 2.dp),
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        val sdb = BuildAggregator.statValue(breakdown, "skillDamageBoost")
        if (sdb != null) {
            Text(
                "Skill Damage Boost (community): ${"%.2f".format(CombatFormulas.skillDamageBoostPct(sdb) * 100)}%",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Unverified,
            )
        }
    }
}

@Composable
private fun ProbabilityRow(row: ProbabilityResult) {
    val formula = StatCalcFormulaConfig.formulas.find { it.id == row.formulaId }
    Row(
        Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.label, color = Palette.Text, fontWeight = FontWeight.Medium)
            val offense = row.offense
            val defense = row.defense
            if (offense != null && defense != null) {
                Text(
                    "${num(offense)} vs ${num(defense)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextFaint,
                )
            }
            row.notes.firstOrNull()?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.Derived)
            }
        }
        Text(formatChance(row), style = MonoStyle, color = if (row.unknown) Palette.TextFaint else Palette.Text)
        Spacer(Modifier.width(Spacing.sm))
        formula?.let { FormulaStatusBadge(it.status) }
        if (row.estimated) {
            Spacer(Modifier.width(Spacing.xs))
            Badge("Estimated stack", Palette.Derived, caps = false)
        }
    }
    Divider()
}

@Composable
private fun FormulaStatusBadge(status: FormulaStatus) {
    val (text, color) = when (status) {
        FormulaStatus.Confirmed -> FormulaStatusLabels.badgeText(status) to Palette.Extracted
        FormulaStatus.Community -> FormulaStatusLabels.badgeText(status) to Palette.Unverified
        FormulaStatus.Estimated -> FormulaStatusLabels.badgeText(status) to Palette.Derived
        FormulaStatus.Unknown -> FormulaStatusLabels.badgeText(status) to Palette.TextMuted
    }
    Badge(text, color, caps = false)
}

@Composable
private fun OpponentEditor(model: AppModel, opponent: OpponentProfile) {
  val keys = listOf(
        "meleeEvasion", "rangedEvasion", "magicEvasion",
        "meleeEndurance", "rangedEndurance", "magicEndurance",
        "meleeHeavyAttackEvasion", "rangedHeavyAttackEvasion", "magicHeavyAttackEvasion",
        "stunResistance", "collisionResistance",
    )
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Example opponent — ${opponent.name}")
        Text(opponent.exampleNote, style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
        Spacer(Modifier.height(Spacing.md))
        keys.forEach { key ->
            OpponentStatField(model, opponent.id, key, opponent.stats[key])
        }
    }
}

@Composable
private fun OpponentStatField(model: AppModel, opponentId: String, key: String, value: Double?) {
    var text by remember(opponentId, key, value) { mutableStateOf(value?.let { formatInput(it) } ?: "") }
    Column(Modifier.padding(vertical = Spacing.xs)) {
        Text(SheetStatCatalog.statLabel(key), style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        BasicTextField(
            value = text,
            onValueChange = { raw ->
                text = raw
                val parsed = StatCalcValidate.parseNumber(raw)
                model.updateStatCalc { st ->
                    st.copy(opponents = st.opponents.map { opp ->
                        if (opp.id != opponentId) opp
                        else {
                            val stats = opp.stats.toMutableMap()
                            if (parsed == null) stats.remove(key) else stats[key] = parsed
                            opp.copy(stats = stats)
                        }
                    })
                }
            },
            textStyle = MonoStyle.copy(color = Palette.Text),
            cursorBrush = SolidColor(Palette.Accent),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        )
    }
}

private fun formatInput(v: Double): String =
    if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()

@Composable
private fun CompareSelectors(model: AppModel, state: StatCalcSavedState) {
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Compare build")
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            state.builds.forEach { b ->
                ActionButton(
                    b.name,
                    { model.updateStatCalc { it.copy(compareBuildId = b.id) } },
                    primary = b.id == state.compareBuildId,
                )
            }
        }
    }
}

@Composable
private fun ComparePanel(
    left: CharacterBuild,
    right: CharacterBuild,
    leftBreak: Map<String, com.solisium.core.statcalc.StatBreakdown>,
    rightBreak: Map<String, com.solisium.core.statcalc.StatBreakdown>,
    opponent: OpponentProfile,
    inputs: CombatInputs,
) {
    val comparison = remember(left, right, leftBreak, rightBreak, opponent, inputs) {
        BuildComparer.compareBuilds(left, right, leftBreak, rightBreak, opponent, inputs)
    }
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Implications")
        comparison.implications.forEach { line ->
            Text("· $line", style = MaterialTheme.typography.bodyMedium, color = Palette.Text, modifier = Modifier.padding(vertical = 2.dp))
        }
        Spacer(Modifier.height(Spacing.md))
        SectionLabel("Combat probabilities (left ${left.name} / right ${right.name})")
        comparison.leftCombat.zip(comparison.rightCombat).forEach { (l, r) ->
            Text(
                "${l.label}: ${formatChance(l)} → ${formatChance(r)}",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Text,
            )
        }
    }
}

@Composable
private fun FormulaCard(formula: com.solisium.core.statcalc.FormulaRecord) {
    Card(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(formula.name, style = MaterialTheme.typography.titleSmall, color = Palette.Text, modifier = Modifier.weight(1f))
            FormulaStatusBadge(formula.status)
        }
        Spacer(Modifier.height(Spacing.xs))
        Text(formula.equation, style = MaterialTheme.typography.bodySmall, color = Palette.Text)
        Text("Applies to: ${formula.appliesTo}", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        Text("Source: ${formula.source}", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
        if (formula.limitations.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.xs))
            Text("Limitations: ${formula.limitations}", style = MaterialTheme.typography.bodySmall, color = Palette.Unverified)
        }
    }
}

private fun modeLabel(mode: CombatMode): String = when (mode) {
    CombatMode.Pve -> "PvE"
    CombatMode.OpenWorld -> "Open world PvP"
    CombatMode.Battlegrounds -> "Battlegrounds"
    CombatMode.Arena -> "Arena"
}

private fun formatChance(row: ProbabilityResult): String = when {
    row.unknown -> "Unknown"
    row.chance == null -> "Unknown"
    else -> pct(row.chance)
}

private fun pct(value: Double?): String =
    if (value == null) "Unknown" else "${"%.2f".format(value * 100)}%"

private fun num(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else "%.1f".format(value)