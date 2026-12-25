package com.solisium.desktop.ui

import androidx.compose.foundation.clickable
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
import com.solisium.core.statcalc.CombatAnalysisEngine
import com.solisium.core.statcalc.CombatRulesetRegistry
import com.solisium.core.statcalc.StatAggregationEngine
import com.solisium.core.statcalc.BuildComparer
import com.solisium.core.statcalc.CharacterBuild
import com.solisium.core.statcalc.CombatEvaluator
import com.solisium.core.statcalc.CombatProbabilityEngine
import com.solisium.core.statcalc.PvpEmpiricalValidation
import com.solisium.core.statcalc.PvpOpponentContext
import com.solisium.core.statcalc.CombatFormulas
import com.solisium.core.statcalc.CombatInputs
import com.solisium.core.statcalc.CombatMode
import com.solisium.core.statcalc.DamageType
import com.solisium.core.statcalc.Facing
import com.solisium.core.statcalc.FormulaStatus
import com.solisium.core.statcalc.FormulaStatusLabels
import com.solisium.core.statcalc.OpponentProfile
import com.solisium.core.statcalc.OpponentProfileKind
import com.solisium.core.statcalc.ProbabilityResult
import com.solisium.core.statcalc.SheetStatCatalog
import com.solisium.core.statcalc.StatCalcFormulaConfig
import com.solisium.core.statcalc.StatCalcPresets
import com.solisium.core.statcalc.StatCalcSavedState
import com.solisium.core.statcalc.StatCalcValidate
import com.solisium.desktop.AppModel
import com.solisium.desktop.StatCalcCalculatorTips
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
    val thresholds = state.thresholds
    val perPoint = state.perPoint
    val ruleset = remember(state.activeRulesetId, state.customRulesets) {
        CombatAnalysisEngine.ruleset(state)
    }
    val breakdown = remember(build, thresholds, perPoint, ruleset, build.sheetStats, build.equipment, build.passives, build.buffs) {
        CombatAnalysisEngine.aggregate(build, ruleset, thresholds, perPoint)
    }
    val compareBreakdown = remember(compareBuild, thresholds, perPoint, ruleset) {
        CombatAnalysisEngine.aggregate(compareBuild, ruleset, thresholds, perPoint)
    }
    var selectedProbability by remember { mutableStateOf<ProbabilityResult?>(null) }
    val forcedHoverTab = remember {
        System.getenv("SOLISIUM_FORCE_HOVER_TIP")?.let { raw ->
            StatCalcTab.entries.find { tab ->
                tab.name.equals(raw, ignoreCase = true) || tab.label.equals(raw, ignoreCase = true)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        PageHeader(
            title = "Combat calculator",
            subtitle = "Global/NA · ${ruleset.gameVersion} · ruleset ${ruleset.id} (${ruleset.status.label}) · " +
                "${StatCalcFormulaConfig.FORMULA_CONFIG_VERSION} — community and estimated formulas are labeled.",
            trailing = {
                HoverTip(StatCalcCalculatorTips.RESET_DEFAULTS) {
                    ActionButton("Reset defaults", { model.resetStatCalcDefaults() })
                }
            },
        )
        Column(Modifier.padding(horizontal = Spacing.xxl)) {
            StatCalcBuildSelector(model, state)
            Spacer(Modifier.height(Spacing.md))
            if (build.isExample) {
                Banner(build.exampleNote)
                Spacer(Modifier.height(Spacing.sm))
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                StatCalcTab.entries.forEach { tab ->
                    HoverTip(
                        tip = StatCalcCalculatorTips.forTab(tab),
                        forceShow = tab == forcedHoverTab,
                    ) {
                        ActionButton(
                            tab.label,
                            { model.selectStatCalcTab(tab) },
                            primary = model.statCalcTab == tab,
                        )
                    }
                }
            }
            StatCalcRulesetBanner(ruleset)
            Spacer(Modifier.height(Spacing.lg))
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            when (model.statCalcTab) {
                StatCalcTab.CharacterStats -> {
                    item { StatCalcBuildIdentityCard(model, build) }
                    item { StatCalcAggregationWarnings(build) }
                    item { StatCalcAttributeRow(model, build) }
                    item { StatCalcCharacterRawSummary(breakdown) }
                    item { StatCalcSheetStatsEditor(model, build) }
                    item { StatCalcAttributesPanel(model, build, thresholds) }
                    item { StatCalcKeyStatBreakdowns(breakdown) }
                }
                StatCalcTab.Equipment -> {
                    item { StatCalcEquipmentPanel(model, build, breakdown) }
                }
                StatCalcTab.DummyTesting -> {
                    item { StatCalcDummyTestingPanel(model, state, build, breakdown) }
                }
                StatCalcTab.PvpProbability -> {
                    item { PvpContextBanner(state.combat) }
                    item { PvpContextControls(model, state, opponent) }
                    item { CombatControls(model, state.combat) }
                    item { CombatResults(breakdown, opponent, state.combat, ruleset) { selectedProbability = it } }
                    item { ProbabilityDetailCard(selectedProbability) }
                    item { AllTypeCombatSummary(breakdown, opponent, state.combat, ruleset) }
                    item {
                        StatCalcDiminishingPanel(
                            breakdown = breakdown,
                            offenseStart = BuildAggregator.statValue(breakdown, "meleeHitChance"),
                            defenseStart = if (state.combat.opponentContext == PvpOpponentContext.Unknown) {
                                null
                            } else {
                                opponent.stats["meleeEvasion"]
                            },
                        )
                    }
                    item { StatCalcPvpObservationPanel(model, state, breakdown, opponent, state.combat, ruleset) }
                }
                StatCalcTab.OpponentProfiles -> {
                    item { OpponentEditor(model, state, opponent) }
                }
                StatCalcTab.BuildComparison -> {
                    item { CompareSelectors(model, state) }
                    item { PvpContextBanner(state.combat) }
                    item {
                        ComparePanel(
                            left = build,
                            right = compareBuild,
                            leftBreak = breakdown,
                            rightBreak = compareBreakdown,
                            opponent = opponent,
                            inputs = state.combat,
                            state = state,
                            ruleset = ruleset,
                        )
                    }
                }
                StatCalcTab.DamageSimulator -> {
                    item { StatCalcDamageSimulatorPanel(state, breakdown, opponent, state.combat, ruleset, model) }
                    item { StatCalcDataExchangePanel(state, build, breakdown) }
                }
                StatCalcTab.PvpMatchups -> {
                    item { PvpContextBanner(state.combat) }
                    item { StatCalcPvpMatchupsPanel(build, breakdown, opponent, state.combat, ruleset) { selectedProbability = it } }
                    item { ProbabilityDetailCard(selectedProbability) }
                }
                StatCalcTab.BuildOptimizer -> {
                    item { StatCalcBuildOptimizerPanel(breakdown, opponent, state.combat, ruleset, perPoint) }
                }
                StatCalcTab.CombatHistory -> {
                    item { StatCalcCombatHistoryPanel(state) }
                }
                StatCalcTab.PatchRuleset -> {
                    item { StatCalcPatchRulesetPanel(state, model) }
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
private fun StatCalcBuildSelector(model: AppModel, state: StatCalcSavedState) {
    HoverTip(StatCalcCalculatorTips.BUILD_SELECTOR) {
        Selector(
            label = "Build",
            options = state.builds.map { it.id to it.name },
            selected = state.activeBuildId,
            onSelect = { id -> model.updateStatCalc { it.copy(activeBuildId = id) } },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PvpContextBanner(combat: CombatInputs) {
    when (combat.opponentContext) {
        PvpOpponentContext.Unknown -> Banner(
            "Unknown defender — showing your character-sheet offensive ratings only. " +
                "Effective PvP probabilities cannot be calculated without opposing defensive stats.",
        )
        PvpOpponentContext.KnownDefender -> Banner(
            "Known defender — probabilities use defender stats you entered. They are calculated, not measured in live PvP.",
        )
        PvpOpponentContext.ScenarioSimulation -> Banner(
            "Scenario simulation — opponent stats come from an illustrative profile. Probabilities are hypothetical, not actual performance.",
        )
    }
}

@Composable
private fun PvpContextControls(model: AppModel, state: StatCalcSavedState, opponent: OpponentProfile) {
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("PvP defender context")
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(
                PvpOpponentContext.Unknown to "Unknown defender",
                PvpOpponentContext.KnownDefender to "Known defender",
                PvpOpponentContext.ScenarioSimulation to "Scenario simulation",
            ).forEach { (ctx, label) ->
                val tip = when (ctx) {
                    PvpOpponentContext.Unknown -> StatCalcCalculatorTips.DEFENDER_UNKNOWN
                    PvpOpponentContext.KnownDefender -> StatCalcCalculatorTips.DEFENDER_KNOWN
                    PvpOpponentContext.ScenarioSimulation -> StatCalcCalculatorTips.DEFENDER_SCENARIO
                }
                HoverTip(tip) {
                    ActionButton(label, {
                        model.updateStatCalc { it.copy(combat = state.combat.copy(opponentContext = ctx)) }
                    }, primary = state.combat.opponentContext == ctx)
                }
            }
        }
        if (state.combat.opponentContext != PvpOpponentContext.Unknown) {
            Spacer(Modifier.height(Spacing.sm))
            Text(
                if (state.combat.opponentContext == PvpOpponentContext.ScenarioSimulation) {
                    "Illustrative opponent profile"
                } else {
                    "Defender profile (enter stats on Opponent profiles tab)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextFaint,
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                state.opponents.forEach { profile ->
                    val selectable = state.combat.opponentContext == PvpOpponentContext.ScenarioSimulation ||
                        profile.profileKind == OpponentProfileKind.UserObserved
                    ActionButton(
                        profile.name,
                        { model.updateStatCalc { it.copy(activeOpponentId = profile.id) } },
                        primary = profile.id == opponent.id,
                        enabled = selectable || profile.id == opponent.id,
                    )
                }
            }
        }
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


private fun formatChance(row: ProbabilityResult?): String = when {
    row == null || row.unknown || row.chance == null -> "Unknown"
    else -> pct(row.chance!!)
}

private fun formatNum(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else "%.1f".format(value)

private fun formatNumNullable(value: Double?): String = when (value) {
    null -> "Unknown"
    else -> formatNum(value)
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Skill base CC chance", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
            Spacer(Modifier.width(Spacing.sm))
            StatCalcNumberField(
                value = combat.skillBaseCcChance,
                onValueChange = { v ->
                    model.updateStatCalc {
                        it.copy(combat = combat.copy(skillBaseCcChance = (v ?: 0.7).coerceIn(0.0, 1.0)))
                    }
                },
            )
        }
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
    ruleset: com.solisium.core.statcalc.CombatRulesetSnapshot,
    onSelect: (ProbabilityResult) -> Unit,
) {
    val results = remember(breakdown, opponent, combat, ruleset) {
        CombatProbabilityEngine.evaluate(breakdown, opponent, combat, ruleset)
    }
    Card(Modifier.fillMaxWidth()) {
        SectionLabel(
            if (combat.opponentContext == PvpOpponentContext.Unknown) {
                "Character-sheet offensive ratings"
            } else {
                "Calculated PvP probabilities"
            },
        )
        results.forEach { row -> ProbabilityRow(row) { onSelect(row) } }
    }
}

@Composable
private fun AllTypeCombatSummary(
    breakdown: Map<String, com.solisium.core.statcalc.StatBreakdown>,
    opponent: OpponentProfile,
    combat: CombatInputs,
    ruleset: com.solisium.core.statcalc.CombatRulesetSnapshot,
) {
    val all = remember(breakdown, opponent, combat, ruleset) {
        CombatEvaluator.allTypeCombat(breakdown, opponent, combat, ruleset)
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
private fun ProbabilityRow(row: ProbabilityResult, onClick: () -> Unit = {}) {
    val formula = StatCalcFormulaConfig.formulas.find { it.id == row.formulaId }
    Row(
        Modifier.fillMaxWidth().padding(vertical = Spacing.xs).clickable(onClick = onClick),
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
        if (row.hypothetical) {
            Spacer(Modifier.width(Spacing.xs))
            Badge("Hypothetical", Palette.Unverified, caps = false)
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
private fun OpponentEditor(model: AppModel, state: StatCalcSavedState, opponent: OpponentProfile) {
    val keys = SheetStatCatalog.statDefs
        .map { it.id }
        .filter {
            it.contains("Evasion") || it.contains("Endurance") || it.contains("Resistance") ||
                it.contains("HeavyAttackEvasion")
        }
    Card(Modifier.fillMaxWidth()) {
        Badge("Scenario profiles", Palette.Unverified, caps = false)
        Spacer(Modifier.height(Spacing.sm))
        Text(opponent.exampleNote, style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
        Spacer(Modifier.height(Spacing.sm))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            state.opponents.forEach { profile ->
                ActionButton(profile.name, {
                    model.updateStatCalc { it.copy(activeOpponentId = profile.id) }
                }, primary = profile.id == opponent.id)
            }
        }
        Spacer(Modifier.height(Spacing.md))
        keys.forEach { key ->
            OpponentStatField(model, opponent.id, key, opponent.stats[key])
        }
        Spacer(Modifier.height(Spacing.sm))
        var saveName by remember(opponent.id) { mutableStateOf("") }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            BasicTextField(
                value = saveName,
                onValueChange = { saveName = it },
                modifier = Modifier.weight(1f),
                textStyle = MonoStyle.copy(color = Palette.Text),
                cursorBrush = SolidColor(Palette.Accent),
            )
            ActionButton("Save profile as…", {
                model.saveOpponentProfileAs(saveName)
                saveName = ""
            }, primary = true)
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
    state: StatCalcSavedState,
    ruleset: com.solisium.core.statcalc.CombatRulesetSnapshot,
) {
    val comparison = remember(left, right, leftBreak, rightBreak, opponent, inputs, state.dummySessions, ruleset) {
        BuildComparer.compareBuilds(left, right, leftBreak, rightBreak, opponent, inputs, state.dummySessions, ruleset)
    }
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Implications")
        comparison.implications.forEach { line ->
            Text("· $line", style = MaterialTheme.typography.bodyMedium, color = Palette.Text, modifier = Modifier.padding(vertical = 2.dp))
        }
        Spacer(Modifier.height(Spacing.md))
        SectionLabel("Survivability tradeoffs")
        comparison.survivabilityNotes.forEach { line ->
            Text("· $line", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        }
        Spacer(Modifier.height(Spacing.md))
        SectionLabel("Dummy testing (measured)")
        comparison.dummyNotes.forEach { line ->
            Text("· $line", style = MaterialTheme.typography.bodySmall, color = Palette.Derived)
        }
        Spacer(Modifier.height(Spacing.md))
        SectionLabel("Equipment source deltas")
        comparison.equipmentSourceDeltas.take(12).forEach { row ->
            if (row.delta != null && row.delta != 0.0) {
                Text(
                    "${row.label}: ${formatNumNullable(row.left)} → ${formatNumNullable(row.right)} (${formatNumNullable(row.delta)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextMuted,
                )
            }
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
        Text("Inputs: ${formula.requiredInputs}", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        Text("Output: ${formula.output}", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        Text("Modes: ${formula.applicableModes}", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        Text("Applies to: ${formula.appliesTo}", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        if (formula.knownExceptions.isNotEmpty()) {
            Text("Exceptions: ${formula.knownExceptions}", style = MaterialTheme.typography.bodySmall, color = Palette.Unverified)
        }
        Text("Source: ${formula.source}", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
        if (formula.dateVerified.isNotEmpty()) {
            Text("Verified: ${formula.dateVerified}", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
        }
        if (formula.limitations.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.xs))
            Text("Limitations: ${formula.limitations}", style = MaterialTheme.typography.bodySmall, color = Palette.Unverified)
        }
    }
}

private fun modeLabel(mode: CombatMode): String = when (mode) {
    CombatMode.Pve -> "PvE"
    CombatMode.OpenWorld -> "General PvP"
    CombatMode.Battlegrounds -> "Battleground"
    CombatMode.Arena -> "Arena"
    CombatMode.GuildVsGuild -> "Guild vs Guild (est.)"
    CombatMode.Siege -> "Siege (est.)"
}

private fun pct(value: Double?): String =
    if (value == null) "Unknown" else "${"%.2f".format(value * 100)}%"

private fun num(value: Double?): String = when (value) {
    null -> "Unknown"
    else -> if (value == value.toLong().toDouble()) value.toLong().toString() else "%.1f".format(value)
}