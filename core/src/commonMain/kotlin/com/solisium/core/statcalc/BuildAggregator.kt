package com.solisium.core.statcalc

object BuildAggregator {
    private val armorSlots = setOf("helmet", "chest", "gloves", "pants", "boots", "cloak")
    private val accessorySlots = setOf("necklace", "bracelet", "ring1", "ring2", "belt")

    fun aggregationWarnings(build: CharacterBuild): List<String> {
        val warnings = mutableListOf<String>()
        if (build.aggregationMode == AggregationMode.Sheet && build.applyAttributeContributions) {
            warnings += "Sheet mode with attribute milestones enabled can double-count stats already baked into sheet totals. Disable attribute contributions or use equipment aggregation."
        }
        if (build.aggregationMode == AggregationMode.Equipment) {
            val hasSheetNumbers = build.sheetStats.values.any { it != null && it != 0.0 }
            if (hasSheetNumbers) {
                warnings += "Equipment mode still stores sheet stat fields; only equipment/passives/buffs/attributes feed the breakdown — sheet totals are not merged to avoid double-counting."
            }
        }
        return warnings
    }

    fun snapshotCombatStats(breakdown: Map<String, StatBreakdown>): Map<String, Double> {
        val keys = listOf(
            "meleeHitChance", "rangedHitChance", "magicHitChance",
            "meleeCriticalHitChance", "rangedCriticalHitChance", "magicCriticalHitChance",
            "meleeHeavyAttackChance", "rangedHeavyAttackChance", "magicHeavyAttackChance",
        )
        return keys.mapNotNull { id ->
            BuildAggregator.statValue(breakdown, id)?.let { id to it }
        }.toMap()
    }

    /**
     * Base sheet attributes plus equipment slot attribute bonuses when summing gear.
     * Milestone and per-point math uses this in equipment aggregation mode.
     */
    fun effectiveAttributes(build: CharacterBuild): Map<AttributeId, Int> {
        val totals = build.attributes.toMutableMap()
        AttributeId.entries.forEach { id -> if (totals[id] == null) totals[id] = 0 }
        if (build.aggregationMode == AggregationMode.Equipment) {
            for (item in build.equipment) {
                if (!item.enabled) continue
                for ((attribute, bonus) in item.attributeBonuses) {
                    if (bonus == 0) continue
                    totals[attribute] = (totals[attribute] ?: 0) + bonus
                }
            }
        }
        return totals.mapValues { (_, value) -> AttributeCalculator.clampAttribute(value) }
    }

    fun aggregateBuild(
        build: CharacterBuild,
        thresholds: List<AttributeThreshold>,
        perPoint: List<PerPointBonus>,
    ): Map<String, StatBreakdown> {
        val ids = SheetStatCatalog.allStatIds(build.sheetStats.keys)
        if (build.aggregationMode == AggregationMode.Sheet) {
            val result = mutableMapOf<String, StatBreakdown>()
            for (statId in ids) {
                val value = build.sheetStats[statId]
                val unknown = value == null
                result[statId] = StatBreakdown(
                    statId = statId,
                    total = if (unknown) null else value,
                    unknown = unknown,
                    contributions = if (unknown) emptyList() else {
                        listOf(StatContribution("sheet", "Character sheet total", value!!))
                    },
                )
            }
            applyToggleStats(build, result)
            return result
        }

        val map = mutableMapOf<String, MutableList<StatContribution>>()
        for (item in build.equipment) {
            if (!item.enabled) continue
            val source = slotSource(item.slot)
            for ((statId, value) in item.baseStats) {
                add(map, statId, StatContribution(source, "${item.name.ifEmpty { item.slot }} base", value))
            }
            for ((statId, value) in item.traits) {
                add(map, statId, StatContribution("traits", "${item.name.ifEmpty { item.slot }} traits", value))
            }
            for ((statId, value) in item.skillBonuses) {
                add(map, statId, StatContribution("passives", "${item.name.ifEmpty { item.slot }} skill", value))
            }
            for (effect in item.conditionalEffects) {
                if (!effect.enabled) continue
                for ((statId, value) in effect.stats) {
                    add(map, statId, StatContribution("conditional", effect.label, value))
                }
            }
        }

        if (build.applyAttributeContributions) {
            val effective = effectiveAttributes(build)
            val fromThresholds = AttributeCalculator.thresholdBonuses(effective, thresholds)
            val fromPerPoint = AttributeCalculator.perPointBonuses(effective, perPoint)
            for ((statId, value) in fromThresholds) {
                add(map, statId, StatContribution("attributes", "Attribute milestones", value))
            }
            for ((statId, value) in fromPerPoint) {
                add(map, statId, StatContribution("attributes", "Attribute per-point", value))
            }
        }

        for (passive in build.passives) {
            if (!passive.enabled) continue
            for ((statId, value) in passive.stats) {
                add(map, statId, StatContribution("passives", passive.label, value))
            }
        }

        for (buff in build.buffs) {
            if (!buff.enabled) continue
            for ((statId, value) in buff.stats) {
                add(map, statId, StatContribution("buffs", buff.label, value))
            }
        }

        return ids.associateWith { statId ->
            val contributions = map[statId] ?: emptyList()
            StatBreakdown(
                statId = statId,
                total = contributions.sumOf { it.value },
                unknown = false,
                contributions = contributions,
            )
        }
    }

    fun statValue(breakdown: Map<String, StatBreakdown>, statId: String): Double? {
        val row = breakdown[statId] ?: return null
        if (row.unknown) return null
        return row.total
    }

    private fun applyToggleStats(build: CharacterBuild, result: MutableMap<String, StatBreakdown>) {
        for (passive in build.passives) {
            if (!passive.enabled) continue
            for ((statId, value) in passive.stats) {
                val current = result[statId] ?: continue
                if (current.unknown || current.total == null) continue
                result[statId] = current.copy(
                    total = current.total + value,
                    contributions = current.contributions + StatContribution("passives", passive.label, value),
                )
            }
        }
        for (buff in build.buffs) {
            if (!buff.enabled) continue
            for ((statId, value) in buff.stats) {
                val current = result[statId] ?: continue
                if (current.unknown || current.total == null) continue
                result[statId] = current.copy(
                    total = current.total + value,
                    contributions = current.contributions + StatContribution("buffs", buff.label, value),
                )
            }
        }
    }

    private fun slotSource(slot: String): String = when {
        slot == "mainHand" || slot == "offHand" -> "weapon"
        slot in armorSlots -> "armor"
        slot in accessorySlots -> "accessory"
        else -> "manual"
    }

    private fun add(
        map: MutableMap<String, MutableList<StatContribution>>,
        statId: String,
        contribution: StatContribution,
    ) {
        if (contribution.value == 0.0) return
        map.getOrPut(statId) { mutableListOf() }.add(contribution)
    }
}