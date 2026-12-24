package com.solisium.desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.solisium.core.statcalc.BuildAggregator
import com.solisium.core.json.JsonParser
import com.solisium.core.json.JsonValue
import com.solisium.core.statcalc.AggregationMode
import com.solisium.core.statcalc.AttributeCalculator
import com.solisium.core.statcalc.AttributeId
import com.solisium.core.statcalc.AttributeThreshold
import com.solisium.core.statcalc.CharacterBuild
import com.solisium.core.statcalc.CombatFormulas
import com.solisium.core.statcalc.CombatMode
import com.solisium.core.statcalc.EquipmentCatalog
import com.solisium.core.statcalc.EquipmentItem
import com.solisium.core.statcalc.FormulaConfidence
import com.solisium.core.statcalc.SheetStatCatalog
import com.solisium.core.statcalc.StatBreakdown
import com.solisium.core.statcalc.StatCalcValidate
import com.solisium.core.statcalc.CombatInputs
import com.solisium.core.statcalc.CombatProbabilityEngine
import com.solisium.core.statcalc.CombatRulesetSnapshot
import com.solisium.core.statcalc.DamageType
import com.solisium.core.statcalc.DummyTestSession
import com.solisium.core.statcalc.DummyTesting
import com.solisium.core.statcalc.DummyType
import com.solisium.core.statcalc.OpponentProfile
import com.solisium.core.statcalc.PvpEmpiricalValidation
import com.solisium.core.statcalc.PvpObservationSession
import com.solisium.core.statcalc.StatCalcSavedState
import com.solisium.core.statcalc.ToggleEffect
import com.solisium.desktop.AppModel
import com.solisium.desktop.theme.MonoStyle
import com.solisium.desktop.theme.Palette
import com.solisium.desktop.theme.Spacing

@Composable
fun StatCalcBuildIdentityCard(model: AppModel, build: CharacterBuild) {
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Build")
        Spacer(Modifier.height(Spacing.sm))
        LabeledField("Build name", build.name) { text ->
            model.updateActiveStatCalcBuild { it.copy(name = text) }
        }
        Spacer(Modifier.height(Spacing.xs))
        LabeledField("Character", build.characterName) { text ->
            model.updateActiveStatCalcBuild { it.copy(characterName = text) }
        }
        Spacer(Modifier.height(Spacing.md))
        Text("Saved builds persist in ~/.solisium/stat-calc.json", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            BasicTextField(
                value = model.statCalcSaveAsText,
                onValueChange = model::onStatCalcSaveAsText,
                modifier = Modifier.weight(1f),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Palette.Text),
                cursorBrush = SolidColor(Palette.Accent),
            )
            ActionButton("Save build as…", { model.saveStatCalcBuildAs() }, primary = true)
        }
        Spacer(Modifier.height(Spacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ActionButton("Delete this build", { model.deleteStatCalcBuild(build.id) })
        }
    }
}

@Composable
private fun LabeledField(label: String, value: String, onChange: (String) -> Unit) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Palette.Text),
        cursorBrush = SolidColor(Palette.Accent),
    )
}

@Composable
fun StatCalcAttributeRow(model: AppModel, build: CharacterBuild) {
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Attributes")
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            AttributeId.entries.forEach { attr ->
                val current = build.attributes[attr] ?: 0
                Column {
                    Text(attr.name.lowercase(), style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
                    StatCalcNumberField(
                        value = current.toDouble(),
                        onValueChange = { v ->
                            val next = AttributeCalculator.clampAttribute((v ?: 0).toInt())
                            model.updateActiveStatCalcBuild { b ->
                                b.copy(attributes = b.attributes + (attr to next))
                            }
                        },
                        width = 72.dp,
                    )
                }
            }
        }
    }
}

@Composable
fun StatCalcSheetStatsEditor(model: AppModel, build: CharacterBuild) {
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Editable sheet totals")
        Text(
            "Every stat can be edited. Clear a field to mark it unknown.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextFaint,
        )
        SheetStatCatalog.statGroups.forEach { group ->
            Spacer(Modifier.height(Spacing.md))
            Text(group, style = MaterialTheme.typography.titleSmall, color = Palette.Text)
            val defs = SheetStatCatalog.statDefs.filter { it.group == group }
            defs.forEach { def ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    Text(
                        def.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextMuted,
                        modifier = Modifier.width(240.dp),
                    )
                    StatCalcNumberField(
                        value = build.sheetStats[def.id],
                        unknownAllowed = true,
                        onValueChange = { parsed ->
                            model.updateActiveStatCalcBuild { b ->
                                b.copy(sheetStats = b.sheetStats + (def.id to parsed))
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun StatBreakdownList(statId: String, breakdown: Map<String, StatBreakdown>) {
    val row = breakdown[statId]
    Card(Modifier.fillMaxWidth()) {
        Text(
            "${SheetStatCatalog.statLabel(statId)}: ${if (row?.unknown == true) "Unknown" else formatNum(row?.total)}",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.Text,
        )
        row?.contributions?.forEach { item ->
            Text(
                "${item.label}: ${formatNum(item.value)} (${item.source})",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextMuted,
            )
        }
    }
}

@Composable
fun StatCalcEquipmentPanel(
    model: AppModel,
    build: CharacterBuild,
    breakdown: Map<String, StatBreakdown>,
) {
    var selectedSlot by remember(build.id) { mutableStateOf(EquipmentCatalog.slots.first().id) }
    val item = build.equipment.find { it.slot == selectedSlot } ?: build.equipment.first()
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Aggregation")
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ActionButton(
                "Sheet totals",
                {
                    model.updateActiveStatCalcBuild { it.copy(aggregationMode = AggregationMode.Sheet) }
                },
                primary = build.aggregationMode == AggregationMode.Sheet,
            )
            ActionButton(
                "Sum equipment",
                {
                    model.updateActiveStatCalcBuild { it.copy(aggregationMode = AggregationMode.Equipment) }
                },
                primary = build.aggregationMode == AggregationMode.Equipment,
            )
        }
        Text(
            "Predator sheet keeps equipment slots empty on purpose. Enter item stats only when you have them.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextFaint,
        )
    }
    Spacer(Modifier.height(Spacing.md))
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            EquipmentCatalog.slots.forEach { slot ->
                ActionButton(slot.label, { selectedSlot = slot.id }, primary = slot.id == selectedSlot)
            }
        }
    }
    Spacer(Modifier.height(Spacing.md))
    Card(Modifier.fillMaxWidth()) {
        Text(EquipmentCatalog.labelFor(item.slot), style = MaterialTheme.typography.titleMedium, color = Palette.Text)
        LabeledField("Item name", item.name) { name ->
            model.updateActiveStatCalcBuild { patchEquipment(it, item.slot) { eq -> eq.copy(name = name) } }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            ActionButton(if (item.enabled) "Enabled" else "Disabled", {
                model.updateActiveStatCalcBuild { patchEquipment(it, item.slot) { eq -> eq.copy(enabled = !eq.enabled) } }
            }, primary = item.enabled)
        }
        StatMapEditor("Base stats", item.baseStats) { next ->
            model.updateActiveStatCalcBuild { patchEquipment(it, item.slot) { eq -> eq.copy(baseStats = next) } }
        }
        StatMapEditor("Traits", item.traits) { next ->
            model.updateActiveStatCalcBuild { patchEquipment(it, item.slot) { eq -> eq.copy(traits = next) } }
        }
        StatMapEditor("Skill bonuses", item.skillBonuses) { next ->
            model.updateActiveStatCalcBuild { patchEquipment(it, item.slot) { eq -> eq.copy(skillBonuses = next) } }
        }
        SectionLabel("Attribute bonuses on item")
        AttributeId.entries.forEach { attr ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(attr.name.lowercase(), Modifier.width(96.dp), color = Palette.TextMuted, style = MaterialTheme.typography.bodySmall)
                StatCalcNumberField(
                    value = (item.attributeBonuses[attr] ?: 0).toDouble(),
                    onValueChange = { v ->
                        val points = (v ?: 0).toInt()
                        model.updateActiveStatCalcBuild {
                            patchEquipment(it, item.slot) { eq ->
                                eq.copy(attributeBonuses = eq.attributeBonuses + (attr to points))
                            }
                        }
                    },
                    width = 80.dp,
                )
            }
        }
        SectionLabel("Conditional effects")
        item.conditionalEffects.forEach { effect ->
            ConditionalEffectRow(
                effect,
                onToggle = {
                    model.updateActiveStatCalcBuild { b ->
                        patchEquipment(b, item.slot) { eq ->
                            eq.copy(
                                conditionalEffects = eq.conditionalEffects.map { row ->
                                    if (row.id == effect.id) row.copy(enabled = !row.enabled) else row
                                },
                            )
                        }
                    }
                },
                onStatsChange = { stats ->
                    model.updateActiveStatCalcBuild {
                        patchEquipment(it, item.slot) { eq ->
                            eq.copy(
                                conditionalEffects = eq.conditionalEffects.map { row ->
                                    if (row.id == effect.id) row.copy(stats = stats) else row
                                },
                            )
                        }
                    }
                },
            )
        }
        ActionButton("Add conditional effect", {
            val id = "cond-${System.currentTimeMillis()}"
            model.updateActiveStatCalcBuild {
                patchEquipment(it, item.slot) { eq ->
                    eq.copy(
                        conditionalEffects = eq.conditionalEffects + ToggleEffect(
                            id = id,
                            label = "Conditional effect",
                            enabled = true,
                            stats = emptyMap(),
                        ),
                    )
                }
            }
        })
    }
    Spacer(Modifier.height(Spacing.md))
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Final stat sources")
        listOf(
            "meleeCriticalHitChance",
            "meleeHitChance",
            "rangedHeavyAttackChance",
            "rangedHeavyAttackEvasion",
            "stunChance",
            "collisionChance",
        ).forEach { id -> StatBreakdownList(id, breakdown) }
        Spacer(Modifier.height(Spacing.md))
        SectionLabel("Passives and buffs")
        StatCalcPassivesBuffsEditor(model, build)
    }
}

private fun patchEquipment(
    build: CharacterBuild,
    slot: String,
    transform: (EquipmentItem) -> EquipmentItem,
): CharacterBuild =
    build.copy(equipment = build.equipment.map { if (it.slot == slot) transform(it) else it })

@Composable
fun StatCalcPassivesBuffsEditor(model: AppModel, build: CharacterBuild) {
    build.passives.forEach { passive ->
        ToggleEffectRow(passive) { next ->
            model.updateActiveStatCalcBuild { b ->
                b.copy(passives = b.passives.map { if (it.id == passive.id) next else it })
            }
        }
    }
    build.buffs.forEach { buff ->
        ToggleEffectRow(buff) { next ->
            model.updateActiveStatCalcBuild { b ->
                b.copy(buffs = b.buffs.map { if (it.id == buff.id) next else it })
            }
        }
        StatMapEditor("${buff.label} stats", buff.stats) { stats ->
            model.updateActiveStatCalcBuild { b ->
                b.copy(buffs = b.buffs.map { if (it.id == buff.id) it.copy(stats = stats) else it })
            }
        }
    }
    ActionButton("Add temporary buff", {
        model.updateActiveStatCalcBuild { b ->
            b.copy(
                buffs = b.buffs + ToggleEffect(
                    id = "buff-${System.currentTimeMillis()}",
                    label = "Temporary buff",
                    enabled = true,
                    stats = mapOf("meleeHitChance" to 0.0),
                ),
            )
        }
    })
}

@Composable
private fun ToggleEffectRow(effect: ToggleEffect, onChange: (ToggleEffect) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ActionButton(if (effect.enabled) "On" else "Off", { onChange(effect.copy(enabled = !effect.enabled)) }, primary = effect.enabled)
        Spacer(Modifier.width(Spacing.sm))
        Text(effect.label, color = Palette.Text, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ConditionalEffectRow(
    effect: ToggleEffect,
    onToggle: () -> Unit,
    onStatsChange: (Map<String, Double>) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ActionButton(if (effect.enabled) "On" else "Off", onToggle, primary = effect.enabled)
        Spacer(Modifier.width(Spacing.sm))
        Text(effect.label, color = Palette.Text, style = MaterialTheme.typography.bodySmall)
    }
    StatMapEditor(effect.label, effect.stats, onStatsChange)
}

@Composable
fun StatMapEditor(title: String, value: Map<String, Double>, onChange: (Map<String, Double>) -> Unit) {
    var pickStat by remember(title) { mutableStateOf(SheetStatCatalog.statDefs.first().id) }
    var amountText by remember(title) { mutableStateOf("0") }
    Column(Modifier.padding(vertical = Spacing.sm)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.Text)
        value.entries.forEach { (id, amt) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${SheetStatCatalog.statLabel(id)}: $amt", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = Palette.Text)
                ActionButton("Remove", onClick = { onChange(value - id) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                SheetStatCatalog.statDefs.forEach { def ->
                    ActionButton(def.label.take(16), { pickStat = def.id }, primary = def.id == pickStat)
                }
            }
            BasicTextField(
                value = amountText,
                onValueChange = { amountText = it },
                textStyle = MonoStyle.copy(color = Palette.Text),
                modifier = Modifier.width(72.dp),
            )
            ActionButton("Add", onClick = {
                val amt = StatCalcValidate.parseNumber(amountText) ?: 0.0
                onChange(value + (pickStat to amt))
            })
        }
    }
}

@Composable
fun StatCalcAttributesPanel(
    model: AppModel,
    build: CharacterBuild,
    thresholds: List<AttributeThreshold>,
) {
    val effective = remember(build.attributes, build.equipment, build.aggregationMode) {
        BuildAggregator.effectiveAttributes(build)
    }
    val bonuses = remember(effective, thresholds) {
        AttributeCalculator.thresholdBonuses(effective, thresholds)
    }
    AttributeId.entries.forEach { id ->
        val sheetValue = build.attributes[id] ?: 0
        val value = effective[id] ?: sheetValue
        val equipmentBonus = if (build.aggregationMode == AggregationMode.Equipment) value - sheetValue else 0
        val next = AttributeCalculator.nextThreshold(id, value, thresholds)
        val distance = AttributeCalculator.distanceToNext(id, value, thresholds)
        Card(Modifier.fillMaxWidth()) {
            Text(id.name.lowercase().replaceFirstChar { it.titlecase() }, style = MaterialTheme.typography.titleMedium, color = Palette.Text)
            StatCalcNumberField(
                value = value.toDouble(),
                onValueChange = { v ->
                    val clamped = AttributeCalculator.clampAttribute((v ?: 0).toInt())
                    model.updateActiveStatCalcBuild { it.copy(attributes = it.attributes + (id to clamped)) }
                },
            )
            if (equipmentBonus != 0) {
                Text(
                    "Includes +$equipmentBonus from equipment attribute bonuses (effective $value for milestones).",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Derived,
                )
            }
            Text(
                "Distance to next threshold: ${distance ?: "Cap reached"}${next?.let { " (next at ${it.value})" } ?: ""}",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextMuted,
            )
            AttributeCalculator.reachedThresholds(id, value, thresholds).forEach { row ->
                Text(
                    "${row.value}: ${row.bonuses} · ${row.confidence}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextFaint,
                )
            }
        }
        Spacer(Modifier.height(Spacing.sm))
    }
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Resulting threshold contributions (reference table)")
        Text(
            "Sheet totals already include attribute bonuses. These rows show the configured milestone table, not added on top of imported sheet mode.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.Unverified,
        )
        bonuses.forEach { (statId, amt) ->
            Text("${SheetStatCatalog.statLabel(statId)}: $amt", color = Palette.Text, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(Spacing.md))
        SectionLabel("Configurable thresholds (bonuses JSON)")
        thresholds.forEachIndexed { index, row ->
            val initial = row.bonuses.entries.joinToString(", ") { "\"${it.key}\": ${it.value}" }.let { "{$it}" }
            var jsonText by remember(row.attribute, row.value, row.bonuses) { mutableStateOf(initial) }
            Text("${row.attribute.name.lowercase()} ${row.value} · ${row.confidence}", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
            BasicTextField(
                value = jsonText,
                onValueChange = { raw ->
                    jsonText = raw
                    runCatching {
                        val body = raw.trim().let { if (it.startsWith("{")) it else "{$it}" }
                        val parsed = JsonParser.parse(body) as JsonValue.Obj
                        val bonusesMap = parsed.fields.mapNotNull { (k, v) ->
                            (v as? JsonValue.Num)?.let { k to it.value }
                        }.toMap()
                        model.updateStatCalc { state ->
                            state.copy(
                                thresholds = state.thresholds.mapIndexed { i, item ->
                                    if (i == index) item.copy(bonuses = bonusesMap) else item
                                },
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                textStyle = MonoStyle.copy(color = Palette.Text),
            )
        }
    }
}

@Composable
fun StatCalcDiminishingPanel(
    breakdown: Map<String, StatBreakdown>,
    offenseStart: Double? = null,
    defenseStart: Double? = null,
) {
    var pair by remember { mutableStateOf(CombatFormulas.MarginalPair.Hit) }
    var increment by remember { mutableStateOf(100.0) }
    var offense by remember { mutableStateOf(offenseStart ?: 1800.0) }
    var defense by remember { mutableStateOf(defenseStart ?: 1200.0) }
    val cap = CombatFormulas.capsFor(CombatMode.OpenWorld, when (pair) {
        CombatFormulas.MarginalPair.Hit -> CombatFormulas.PairKind.Hit
        CombatFormulas.MarginalPair.Crit -> CombatFormulas.PairKind.Crit
        CombatFormulas.MarginalPair.Heavy -> CombatFormulas.PairKind.Heavy
        else -> CombatFormulas.PairKind.Hit
    })
    val marginal = CombatFormulas.marginalBenefitPerIncrement(offense, defense, pair, cap, increment)
  Card(Modifier.fillMaxWidth()) {
        SectionLabel("Stat investment (marginal benefit)")
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ActionButton("+50", { increment = 50.0 }, primary = increment == 50.0)
            ActionButton("+100", { increment = 100.0 }, primary = increment == 100.0)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            listOf(
                CombatFormulas.MarginalPair.Hit to "Hit vs Evasion",
                CombatFormulas.MarginalPair.Crit to "Crit vs Endurance",
                CombatFormulas.MarginalPair.Heavy to "Heavy vs HAE",
                CombatFormulas.MarginalPair.Evasion to "Evasion vs Hit",
                CombatFormulas.MarginalPair.Endurance to "Endurance vs Crit",
                CombatFormulas.MarginalPair.Hae to "HAE vs Heavy",
            ).forEach { (kind, label) ->
                ActionButton(label, { pair = kind }, primary = pair == kind)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Column {
                Text("Offensive stat", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
                StatCalcNumberField(value = offense, onValueChange = { offense = it ?: 0.0 })
            }
            Column {
                Text("Defensive stat", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
                StatCalcNumberField(value = defense, onValueChange = { defense = it ?: 0.0 })
            }
        }
        Text(
            "Marginal benefit of +${increment.toInt()}: ${"%.2f".format(marginal * 100)} percentage points",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.Derived,
        )
        Text("Community curves; PvP open-world caps apply when relevant.", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
        Spacer(Modifier.height(Spacing.sm))
        val sample = remember(offense, defense, pair, cap) {
            (0 until 24).map { i ->
                val off = 500.0 + i * 150.0
                val chance = when (pair) {
                    CombatFormulas.MarginalPair.Hit -> CombatFormulas.hitChance(off, defense, cap)
                    CombatFormulas.MarginalPair.Crit -> CombatFormulas.critChance(off, defense, cap)
                    CombatFormulas.MarginalPair.Heavy -> CombatFormulas.heavyAttackChance(off, defense, cap)
                    CombatFormulas.MarginalPair.Evasion -> CombatFormulas.evasionChance(off, defense, cap)
                    CombatFormulas.MarginalPair.Endurance -> 1.0 - CombatFormulas.critChance(defense, off, cap)
                    CombatFormulas.MarginalPair.Hae -> 1.0 - CombatFormulas.heavyAttackChance(defense, off, cap)
                }
                off to chance
            }
        }
        val maxChance = remember(sample) { sample.maxOfOrNull { it.second }?.coerceAtLeast(0.01) ?: 1.0 }
        Text("Chance curve (offense stat on X-axis)", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val padX = 28f
            val padY = 16f
            val w = size.width - padX * 2
            val h = size.height - padY * 2
            if (sample.size < 2 || w <= 0 || h <= 0) return@Canvas
            val path = Path()
            sample.forEachIndexed { index, (_, chance) ->
                val x = padX + w * index / (sample.lastIndex.coerceAtLeast(1))
                val y = padY + h * (1f - (chance / maxChance).toFloat())
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path,
                color = Palette.Derived,
                style = Stroke(width = 2.5f, cap = StrokeCap.Round),
            )
            drawLine(
                color = Palette.TextFaint.copy(alpha = 0.35f),
                start = Offset(padX, padY + h),
                end = Offset(padX + w, padY + h),
                strokeWidth = 1f,
            )
            drawLine(
                color = Palette.TextFaint.copy(alpha = 0.35f),
                start = Offset(padX, padY),
                end = Offset(padX, padY + h),
                strokeWidth = 1f,
            )
        }
        Text(
            "Sample: offense ${sample.first().first.toInt()} → ${"%.1f".format(sample.first().second * 100)}% · " +
                "${sample.last().first.toInt()} → ${"%.1f".format(sample.last().second * 100)}%",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextMuted,
        )
    }
}

@Composable
fun StatCalcAggregationWarnings(build: CharacterBuild) {
    val warnings = remember(build) { BuildAggregator.aggregationWarnings(build) }
    if (warnings.isEmpty()) return
    Card(Modifier.fillMaxWidth()) {
        warnings.forEach { w ->
            Text(w, style = MaterialTheme.typography.bodySmall, color = Palette.Unverified)
        }
    }
}

@Composable
fun StatCalcKeyStatBreakdowns(breakdown: Map<String, StatBreakdown>) {
    val keys = listOf(
        "meleeHitChance", "meleeCriticalHitChance", "rangedHeavyAttackChance",
        "rangedHeavyAttackEvasion", "meleeEvasion", "meleeEndurance",
    )
    keys.forEach { id ->
        StatBreakdownList(id, breakdown)
    }
}

@Composable
fun StatCalcCharacterRawSummary(breakdown: Map<String, StatBreakdown>) {
    val offense = listOf(
        "meleeHitChance" to "Melee Hit",
        "rangedHitChance" to "Ranged Hit",
        "magicHitChance" to "Magic Hit",
        "meleeCriticalHitChance" to "Melee Critical Hit",
        "meleeHeavyAttackChance" to "Melee Heavy Attack",
        "rangedHeavyAttackChance" to "Ranged Heavy Attack",
    )
    val defense = listOf(
        "meleeEvasion" to "Melee Evasion",
        "meleeEndurance" to "Melee Endurance",
        "meleeHeavyAttackEvasion" to "Melee Heavy Attack Evasion",
        "stunResistance" to "Stun Resistance",
        "collisionResistance" to "Collision Resistance",
    )
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("What your character has (sheet totals)")
        Text(
            "Measured dummy results and PvP probabilities live on other tabs. These are character-sheet ratings only.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextFaint,
        )
        Spacer(Modifier.height(Spacing.sm))
        Text("Offensive", style = MaterialTheme.typography.titleSmall, color = Palette.Text)
        offense.forEach { (id, label) ->
            val v = BuildAggregator.statValue(breakdown, id)
            Text("$label: ${if (v == null) "Unknown" else formatNum(v)}", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        }
        Spacer(Modifier.height(Spacing.sm))
        Text("Defensive", style = MaterialTheme.typography.titleSmall, color = Palette.Text)
        defense.forEach { (id, label) ->
            val v = BuildAggregator.statValue(breakdown, id)
            Text("$label: ${if (v == null) "Unknown" else formatNum(v)}", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        }
    }
}

@Composable
fun StatCalcDummyTestingPanel(
    model: AppModel,
    state: StatCalcSavedState,
    build: CharacterBuild,
    breakdown: Map<String, StatBreakdown>,
) {
    var dummyType by remember { mutableStateOf(DummyType.StandardPractice) }
    var duration by remember { mutableStateOf(60.0) }
    var rotationSec by remember { mutableStateOf(12.0) }
    var totalDamage by remember { mutableStateOf(0.0) }
    var attacks by remember { mutableStateOf(0.0) }
    var crits by remember { mutableStateOf(0.0) }
    var heavies by remember { mutableStateOf(0.0) }
    var glances by remember { mutableStateOf(0.0) }
    var weaponNotes by remember { mutableStateOf("") }
    var skillRotation by remember { mutableStateOf("") }
    var buffsDebuffs by remember { mutableStateOf("") }
    var damageCsv by remember { mutableStateOf("") }
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Record dummy session (measured)")
        Text(
            "Dummy damage is observed training performance — not PvP hit chance and not an opponent's stats.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextFaint,
        )
        Spacer(Modifier.height(Spacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            DummyType.entries.forEach { type ->
                ActionButton(type.label, { dummyType = type }, primary = dummyType == type)
            }
        }
        fieldRow("Duration (sec)", duration) { duration = it ?: 0.0 }
        fieldRow("Rotation length (sec)", rotationSec) { rotationSec = it ?: 0.0 }
        fieldRow("Total damage", totalDamage) { totalDamage = it ?: 0.0 }
        fieldRow("Attack count", attacks) { attacks = it ?: 0.0 }
        fieldRow("Critical hits", crits) { crits = it ?: 0.0 }
        fieldRow("Heavy attacks", heavies) { heavies = it ?: 0.0 }
        fieldRow("Glancing hits (if noted)", glances) { glances = it ?: 0.0 }
        multilineField("Weapon combination", weaponNotes) { weaponNotes = it }
        multilineField("Skill rotation", skillRotation) { skillRotation = it }
        multilineField("Buffs / debuffs active", buffsDebuffs) { buffsDebuffs = it }
        multilineField("Individual damage values (comma-separated)", damageCsv) { damageCsv = it }
        Spacer(Modifier.height(Spacing.sm))
        ActionButton("Save session", {
            val damages = damageCsv.split(',', ' ', ';').mapNotNull { StatCalcValidate.parseNumber(it.trim()) }
            val snapshot = BuildAggregator.snapshotCombatStats(breakdown)
            model.addDummyTestSession(
                DummyTestSession(
                    id = "dummy-${System.currentTimeMillis()}",
                    buildId = build.id,
                    dummyType = dummyType,
                    weaponNotes = weaponNotes,
                    characterStatsSnapshot = snapshot,
                    skillRotation = skillRotation,
                    buffsDebuffs = buffsDebuffs,
                    durationSec = duration,
                    rotationSec = rotationSec,
                    totalDamage = totalDamage,
                    attackCount = attacks.toInt(),
                    criticalHits = crits.toInt(),
                    heavyAttacks = heavies.toInt(),
                    glancingHits = glances.toInt(),
                    damageValues = damages,
                    notes = "",
                ),
            )
        }, primary = true)
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        state.dummySessions.filter { it.buildId == build.id }.forEach { session ->
            val metrics = DummyTesting.analyze(session)
            Card(Modifier.fillMaxWidth()) {
                Text("${session.dummyType.label} · ${session.durationSec.toInt()}s", color = Palette.Text)
                Text(
                    "DPS ${metrics.dps?.let { "%.0f".format(it) } ?: "—"} · Min/max ${metrics.minDamage?.let { "%.0f".format(it) } ?: "—"}/${metrics.maxDamage?.let { "%.0f".format(it) } ?: "—"} · Dmg/rotation ${metrics.damagePerRotation?.let { "%.0f".format(it) } ?: "—"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextMuted,
                )
                Text(
                    "Crit ${pct(metrics.critFrequency)} · Heavy ${pct(metrics.heavyFrequency)} · Glance ${pct(metrics.glanceFrequency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Derived,
                )
                if (metrics.damageDistribution.isNotEmpty()) {
                    Text(
                        "Distribution: " + metrics.damageDistribution.entries.joinToString { "${it.key}=${it.value}" },
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextFaint,
                    )
                }
            }
        }
    }
}

@Composable
private fun multilineField(label: String, value: String, onChange: (String) -> Unit) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        textStyle = MonoStyle.copy(color = Palette.Text),
    )
}

@Composable
private fun fieldRow(label: String, value: Double, onValue: (Double?) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
        Text(label, modifier = Modifier.width(160.dp), style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        StatCalcNumberField(value = value, onValueChange = onValue, width = 120.dp)
    }
}

private fun pct(value: Double?): String = when (value) {
    null -> "—"
    else -> "${"%.1f".format(value * 100)}%"
}

@Composable
fun StatCalcPvpObservationPanel(
    model: AppModel,
    state: StatCalcSavedState,
    breakdown: Map<String, StatBreakdown>,
    opponent: OpponentProfile,
    combat: CombatInputs,
    ruleset: CombatRulesetSnapshot,
) {
    var label by remember { mutableStateOf("Manual meter entry") }
    var attempts by remember { mutableStateOf(100.0) }
    var hits by remember { mutableStateOf(95.0) }
    var crits by remember { mutableStateOf(40.0) }
    var heavies by remember { mutableStateOf(20.0) }
    var glances by remember { mutableStateOf(0.0) }
    var duration by remember { mutableStateOf(120.0) }
    var damageCsv by remember { mutableStateOf("") }
    var skillNotes by remember { mutableStateOf("") }
    val predicted = remember(breakdown, opponent, combat, ruleset) {
        CombatProbabilityEngine.evaluate(breakdown, opponent, combat, ruleset)
    }
    Card(Modifier.fillMaxWidth()) {
        SectionLabel("Empirical PvP validation (manual entry)")
        Text(
            "Enter combat-meter style counts. This does not infer an opponent's exact defensive stats.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextFaint,
        )
        fieldRow("Duration (sec)", duration) { duration = it ?: 0.0 }
        fieldRow("Attempts", attempts) { attempts = it ?: 0.0 }
        fieldRow("Hits", hits) { hits = it ?: 0.0 }
        fieldRow("Critical hits", crits) { crits = it ?: 0.0 }
        fieldRow("Heavy attacks", heavies) { heavies = it ?: 0.0 }
        fieldRow("Glancing hits", glances) { glances = it ?: 0.0 }
        multilineField("Skill usage notes", skillNotes) { skillNotes = it }
        multilineField("Damage values (comma-separated)", damageCsv) { damageCsv = it }
        ActionButton("Compare to prediction", {
            val damages = damageCsv.split(',', ' ', ';').mapNotNull { StatCalcValidate.parseNumber(it.trim()) }
            val session = PvpObservationSession(
                id = "pvp-${System.currentTimeMillis()}",
                buildId = state.activeBuildId,
                label = label,
                damageType = combat.damageType,
                attempts = attempts.toInt(),
                hits = hits.toInt(),
                criticalHits = crits.toInt(),
                heavyAttacks = heavies.toInt(),
                glancingHits = glances.toInt(),
                durationSec = duration,
                damageValues = damages,
                skillUsageNotes = skillNotes,
                notes = "",
            )
            model.addPvpObservation(session)
        }, primary = true)
        val last = state.pvpObservations.lastOrNull { it.buildId == state.activeBuildId }
        if (last != null) {
            Spacer(Modifier.height(Spacing.sm))
            PvpEmpiricalValidation.compare(predicted, last).forEach { row ->
                val ci = if (row.observedCiLow != null && row.observedCiHigh != null) {
                    " · 95% CI ${pct(row.observedCiLow)}–${pct(row.observedCiHigh)}"
                } else {
                    ""
                }
                Text(
                    "${row.metric}: predicted ${pct(row.predicted)} · observed ${pct(row.observed)} (n=${row.observations})$ci",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (row.sufficientSample) Palette.Text else Palette.Unverified,
                )
                if (row.note.isNotEmpty()) {
                    Text(row.note, style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
                }
            }
        }
    }
}

@Composable
fun StatCalcNumberField(
    value: Double?,
    onValueChange: (Double?) -> Unit,
    unknownAllowed: Boolean = false,
    width: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Unspecified,
) {
    var text by remember(value) {
        mutableStateOf(
            when (value) {
                null -> if (unknownAllowed) "" else "0"
                else -> if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()
            },
        )
    }
    BasicTextField(
        value = text,
        onValueChange = { raw ->
            text = raw
            onValueChange(
                when {
                    raw.isBlank() && unknownAllowed -> null
                    raw.isBlank() -> 0.0
                    else -> StatCalcValidate.parseNumber(raw)
                },
            )
        },
        modifier = if (width == androidx.compose.ui.unit.Dp.Unspecified) Modifier.fillMaxWidth() else Modifier.width(width),
        textStyle = MonoStyle.copy(color = Palette.Text),
        cursorBrush = SolidColor(Palette.Accent),
    )
}

private fun formatNum(value: Double?): String =
    when (value) {
        null -> "—"
        else -> if (value == value.toLong().toDouble()) value.toLong().toString() else "%.2f".format(value)
    }