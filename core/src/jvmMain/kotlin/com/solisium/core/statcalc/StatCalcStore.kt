package com.solisium.core.statcalc

import com.solisium.core.json.JsonParser
import com.solisium.core.json.JsonValue
import java.nio.file.Files
import java.nio.file.Path

/** Persisted TL combat calculator state under ~/.solisium/stat-calc.json. */
class StatCalcStore(
    private val home: Path = Path.of(System.getProperty("user.home"), ".solisium"),
) {
    fun path(): Path = home.resolve("stat-calc.json")

    fun load(): StatCalcSavedState? {
        val file = path()
        if (!Files.isRegularFile(file)) return null
        return runCatching { decode(Files.readString(file)) }.getOrNull()
    }

    fun save(state: StatCalcSavedState) {
        Files.createDirectories(home)
        Files.writeString(path(), encode(state))
    }

    fun clear() {
        Files.deleteIfExists(path())
    }

    private fun encode(state: StatCalcSavedState): String = buildString {
        append("{\n")
        append("  \"version\": ${state.version},\n")
        append("  \"activeBuildId\": ${q(state.activeBuildId)},\n")
        append("  \"compareBuildId\": ${state.compareBuildId?.let { q(it) } ?: "null"},\n")
        append("  \"activeOpponentId\": ${q(state.activeOpponentId)},\n")
        append("  \"combat\": ${encodeCombat(state.combat)},\n")
        append("  \"builds\": [\n")
        state.builds.forEachIndexed { i, b ->
            append(encodeBuild(b, indent = "    "))
            if (i < state.builds.lastIndex) append(",")
            append("\n")
        }
        append("  ],\n")
        append("  \"opponents\": [\n")
        state.opponents.forEachIndexed { i, o ->
            append(encodeOpponent(o, indent = "    "))
            if (i < state.opponents.lastIndex) append(",")
            append("\n")
        }
        append("  ],\n")
        append("  \"thresholds\": ").append(encodeThresholds(state.thresholds)).append(",\n")
        append("  \"perPoint\": ").append(encodePerPoint(state.perPoint)).append(",\n")
        append("  \"dummySessions\": [\n")
        state.dummySessions.forEachIndexed { i, s ->
            append(encodeDummySession(s, "    "))
            if (i < state.dummySessions.lastIndex) append(",")
            append("\n")
        }
        append("  ],\n")
        append("  \"pvpObservations\": [\n")
        state.pvpObservations.forEachIndexed { i, s ->
            append(encodePvpObservation(s, "    "))
            if (i < state.pvpObservations.lastIndex) append(",")
            append("\n")
        }
        append("  ],\n")
        append("  \"activeRulesetId\": ").append(q(state.activeRulesetId)).append(",\n")
        append("  \"customRulesets\": [\n")
        state.customRulesets.forEachIndexed { i, r ->
            append(encodeRuleset(r, "    "))
            if (i < state.customRulesets.lastIndex) append(",")
            append("\n")
        }
        append("  ],\n")
        append("  \"damageSkills\": [\n")
        state.damageSkills.forEachIndexed { i, s ->
            append(encodeDamageSkill(s, "    "))
            if (i < state.damageSkills.lastIndex) append(",")
            append("\n")
        }
        append("  ],\n")
        append("  \"damageSimulation\": ").append(encodeDamageSimulation(state.damageSimulation)).append(",\n")
        append("  \"combatHistory\": [\n")
        state.combatHistory.forEachIndexed { i, h ->
            append(encodeHistory(h, "    "))
            if (i < state.combatHistory.lastIndex) append(",")
            append("\n")
        }
        append("  ]\n")
        append("}\n")
    }

    private fun decode(text: String): StatCalcSavedState {
        val root = JsonParser.parse(text).asObj()
        val version = root.long("version")?.toInt() ?: 1
        val builds = root.arr("builds").map { decodeBuild(it.asObj()) }
        val opponents = root.arr("opponents").map { decodeOpponent(it.asObj()) }
        val thresholdRows = root.arr("thresholds")
        val perPointRows = root.arr("perPoint")
        val dummyRows = root.arr("dummySessions")
        val pvpRows = root.arr("pvpObservations")
        val rulesetRows = root.arr("customRulesets")
        val historyRows = root.arr("combatHistory")
        val damageSkillRows = root.arr("damageSkills")
        return StatCalcSavedState(
            version = version.coerceAtLeast(4),
            builds = builds.ifEmpty { StatCalcPresets.defaultBuilds() },
            opponents = opponents.ifEmpty { StatCalcPresets.defaultOpponents() },
            activeBuildId = root.str("activeBuildId") ?: builds.first().id,
            compareBuildId = root.str("compareBuildId"),
            activeOpponentId = root.str("activeOpponentId") ?: opponents.first().id,
            combat = root.obj("combat")?.let { decodeCombat(it) } ?: StatCalcPresets.defaultCombatInputs(),
            thresholds = if (thresholdRows.isEmpty()) {
                StatCalcFormulaConfig.defaultThresholds
            } else {
                thresholdRows.mapNotNull { decodeThreshold(it as? JsonValue.Obj) }
            },
            perPoint = if (perPointRows.isEmpty()) {
                StatCalcFormulaConfig.defaultPerPoint
            } else {
                perPointRows.mapNotNull { decodePerPoint(it as? JsonValue.Obj) }
            },
            dummySessions = dummyRows.mapNotNull { decodeDummySession(it as? JsonValue.Obj) },
            pvpObservations = pvpRows.mapNotNull { decodePvpObservation(it as? JsonValue.Obj) },
            activeRulesetId = root.str("activeRulesetId") ?: CombatRulesetRegistry.DEFAULT_ID,
            customRulesets = rulesetRows.mapNotNull { decodeRuleset(it as? JsonValue.Obj) },
            combatHistory = historyRows.mapNotNull { decodeHistory(it as? JsonValue.Obj) },
            damageSkills = damageSkillRows.mapNotNull { decodeDamageSkill(it as? JsonValue.Obj) },
            damageSimulation = root.obj("damageSimulation")?.let { decodeDamageSimulation(it) }
                ?: DamageSimulationConfig(),
        ).let { SheetOwnerLabels.migrateState(it, null) }
    }

    private fun encodeDamageSimulation(cfg: DamageSimulationConfig): String = buildString {
        append("{\n")
        append("    \"useSheetDamageBonuses\": ").append(cfg.useSheetDamageBonuses)
        cfg.critDamageDealtPct?.let { append(",\n    \"critDamageDealtPct\": ").append(it) }
        cfg.critDamageResistPct?.let { append(",\n    \"critDamageResistPct\": ").append(it) }
        cfg.heavyDamageDealtPct?.let { append(",\n    \"heavyDamageDealtPct\": ").append(it) }
        cfg.heavyDamageResistPct?.let { append(",\n    \"heavyDamageResistPct\": ").append(it) }
        append("\n  }")
    }

    private fun decodeDamageSimulation(obj: JsonValue.Obj): DamageSimulationConfig = DamageSimulationConfig(
        critDamageDealtPct = obj.double("critDamageDealtPct"),
        critDamageResistPct = obj.double("critDamageResistPct"),
        heavyDamageDealtPct = obj.double("heavyDamageDealtPct"),
        heavyDamageResistPct = obj.double("heavyDamageResistPct"),
        useSheetDamageBonuses = obj.bool("useSheetDamageBonuses") ?: true,
    )

    fun exportStateJson(state: StatCalcSavedState): String = encode(state)

    fun importStateJson(text: String): StatCalcSavedState? = runCatching { decode(text) }.getOrNull()

    fun exportBuildJson(build: CharacterBuild): String = encodeBuild(build, indent = "  ")

    fun importBuildJson(text: String): CharacterBuild? = runCatching {
        decodeBuild(JsonParser.parse(text).asObj())
    }.getOrNull()

    fun exportStatsCsv(breakdown: Map<String, StatBreakdown>): String {
        val header = "statId,total,unknown,contributions"
        val rows = breakdown.values.sortedBy { it.statId }.map { row ->
            val contrib = row.contributions.joinToString("|") { "${it.source}:${it.label}:${it.value}" }
            "${row.statId},${row.total ?: ""},${row.unknown},\"$contrib\""
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    fun importStatsCsv(text: String): Map<String, StatBreakdown> {
        return text.lineSequence().drop(1).mapNotNull { line ->
            val parts = line.split(",", limit = 4)
            if (parts.size < 3) return@mapNotNull null
            val id = parts[0]
            val total = parts[1].toDoubleOrNull()
            val unknown = parts[2].toBooleanStrictOrNull() ?: false
            id to StatBreakdown(id, total, unknown, emptyList())
        }.toMap()
    }

    fun exportDummySessionsJson(sessions: List<DummyTestSession>): String = buildString {
        append("[\n")
        sessions.forEachIndexed { i, s ->
            append(encodeDummySession(s, "  "))
            if (i < sessions.lastIndex) append(",")
            append("\n")
        }
        append("]")
    }

    fun importDummySessionsJson(text: String): List<DummyTestSession> =
        (JsonParser.parse(text) as? JsonValue.Arr)?.items?.mapNotNull { decodeDummySession(it as? JsonValue.Obj) }
            ?: emptyList()

    fun exportPvpObservationsJson(sessions: List<PvpObservationSession>): String = buildString {
        append("[\n")
        sessions.forEachIndexed { i, s ->
            append(encodePvpObservation(s, "  "))
            if (i < sessions.lastIndex) append(",")
            append("\n")
        }
        append("]")
    }

    fun importPvpObservationsJson(text: String): List<PvpObservationSession> =
        (JsonParser.parse(text) as? JsonValue.Arr)?.items?.mapNotNull { decodePvpObservation(it as? JsonValue.Obj) }
            ?: emptyList()

    private fun decodeBuild(obj: JsonValue.Obj): CharacterBuild {
        val attrs = mutableMapOf<AttributeId, Int>()
        obj.obj("attributes")?.fields?.forEach { (key, value) ->
            val id = attributeId(key) ?: return@forEach
            attrs[id] = when (value) {
                is JsonValue.Num -> value.value.toInt()
                is JsonValue.Str -> value.value.toIntOrNull() ?: 0
                else -> 0
            }
        }
        val sheet = mutableMapOf<String, Double?>()
        obj.obj("sheetStats")?.fields?.forEach { (key, value) ->
            sheet[key] = when (value) {
                is JsonValue.Null -> null
                is JsonValue.Num -> value.value
                is JsonValue.Str -> value.value.toDoubleOrNull()
                else -> null
            }
        }
        val preset = when (obj.str("preset")) {
            "predator" -> BuildPreset.Predator
            "gladiator" -> BuildPreset.Gladiator
            else -> BuildPreset.Custom
        }
        val mode = when (obj.str("aggregationMode")) {
            "equipment" -> AggregationMode.Equipment
            else -> AggregationMode.Sheet
        }
        return CharacterBuild(
            id = obj.str("id") ?: "build",
            name = obj.str("name") ?: "Build",
            preset = preset,
            isExample = obj.bool("isExample") == true,
            exampleNote = obj.str("exampleNote") ?: "",
            aggregationMode = mode,
            characterName = obj.str("characterName") ?: "",
            attributes = if (attrs.isEmpty()) AttributeId.entries.associateWith { 0 } else attrs,
            sheetStats = sheet.ifEmpty { SheetStatCatalog.emptySheetStats() },
            equipment = decodeEquipment(obj.arr("equipment")),
            passives = decodeToggles(obj.arr("passives")),
            buffs = decodeToggles(obj.arr("buffs")),
            applyAttributeContributions = obj.bool("applyAttributeContributions") == true,
            notes = obj.str("notes") ?: "",
        )
    }

    private fun decodeToggles(items: List<JsonValue>): List<ToggleEffect> =
        items.mapNotNull { item ->
            val obj = item as? JsonValue.Obj ?: return@mapNotNull null
            val stats = mutableMapOf<String, Double>()
            obj.obj("stats")?.fields?.forEach { (k, v) ->
                (v as? JsonValue.Num)?.let { stats[k] = it.value }
            }
            ToggleEffect(
                id = obj.str("id") ?: "",
                label = obj.str("label") ?: "",
                enabled = obj.bool("enabled") == true,
                stats = stats,
                condition = obj.str("condition") ?: "",
            )
        }

    private fun decodeOpponent(obj: JsonValue.Obj): OpponentProfile {
        val stats = mutableMapOf<String, Double>()
        obj.obj("stats")?.fields?.forEach { (k, v) ->
            (v as? JsonValue.Num)?.let { stats[k] = it.value }
        }
        val isExample = obj.bool("isExample") == true
        val kind = when (obj.str("profileKind")) {
            "userObserved" -> OpponentProfileKind.UserObserved
            "illustrativeScenario" -> OpponentProfileKind.IllustrativeScenario
            else -> if (isExample) OpponentProfileKind.IllustrativeScenario else OpponentProfileKind.UserObserved
        }
        return OpponentProfile(
            id = obj.str("id") ?: "opponent",
            name = obj.str("name") ?: "Opponent",
            isExample = isExample,
            exampleNote = obj.str("exampleNote") ?: "",
            stats = stats,
            profileKind = kind,
        )
    }

    private fun decodeCombat(obj: JsonValue.Obj): CombatInputs = CombatInputs(
        mode = when (obj.str("mode")) {
            "pve" -> CombatMode.Pve
            "battlegrounds" -> CombatMode.Battlegrounds
            "arena" -> CombatMode.Arena
            "guildVsGuild" -> CombatMode.GuildVsGuild
            "siege" -> CombatMode.Siege
            else -> CombatMode.OpenWorld
        },
        damageType = when (obj.str("damageType")) {
            "ranged" -> DamageType.Ranged
            "magic" -> DamageType.Magic
            else -> DamageType.Melee
        },
        facing = when (obj.str("facing")) {
            "front" -> Facing.Front
            "side" -> Facing.Side
            "back" -> Facing.Back
            else -> Facing.None
        },
        includePvpStats = obj.bool("includePvpStats") != false,
        includeBossStats = obj.bool("includeBossStats") == true,
        includeDirectional = obj.bool("includeDirectional") == true,
        skillBaseCcChance = obj.double("skillBaseCcChance") ?: 0.7,
        opponentContext = when (obj.str("opponentContext")) {
            "scenarioSimulation" -> PvpOpponentContext.ScenarioSimulation
            "knownDefender" -> PvpOpponentContext.KnownDefender
            else -> PvpOpponentContext.Unknown
        },
    )

    private fun encodeBuild(build: CharacterBuild, indent: String): String = buildString {
        append(indent).append("{\n")
        append(indent).append("  \"id\": ").append(q(build.id)).append(",\n")
        append(indent).append("  \"name\": ").append(q(build.name)).append(",\n")
        append(indent).append("  \"preset\": ").append(q(build.preset.name.lowercase())).append(",\n")
        append(indent).append("  \"isExample\": ").append(build.isExample).append(",\n")
        append(indent).append("  \"exampleNote\": ").append(q(build.exampleNote)).append(",\n")
        append(indent).append("  \"aggregationMode\": ")
            .append(q(if (build.aggregationMode == AggregationMode.Equipment) "equipment" else "sheet"))
            .append(",\n")
        append(indent).append("  \"characterName\": ").append(q(build.characterName)).append(",\n")
        append(indent).append("  \"applyAttributeContributions\": ").append(build.applyAttributeContributions).append(",\n")
        append(indent).append("  \"notes\": ").append(q(build.notes)).append(",\n")
        append(indent).append("  \"attributes\": {\n")
        build.attributes.entries.forEachIndexed { i, (k, v) ->
            append(indent).append("    \"${k.name.lowercase()}\": $v")
            if (i < build.attributes.size - 1) append(",")
            append("\n")
        }
        append(indent).append("  },\n")
        append(indent).append("  \"sheetStats\": {\n")
        val sheetEntries = build.sheetStats.entries.toList()
        sheetEntries.forEachIndexed { i, (k, v) ->
            append(indent).append("    ").append(q(k)).append(": ")
            if (v == null) append("null") else append(v)
            if (i < sheetEntries.lastIndex) append(",")
            append("\n")
        }
        append(indent).append("  },\n")
        append(indent).append("  \"equipment\": ").append(encodeEquipment(build.equipment, indent)).append(",\n")
        append(indent).append("  \"passives\": ").append(encodeToggles(build.passives, indent)).append(",\n")
        append(indent).append("  \"buffs\": ").append(encodeToggles(build.buffs, indent)).append("\n")
        append(indent).append("}")
    }

    private fun decodeEquipment(items: List<JsonValue>): List<EquipmentItem> {
        if (items.isEmpty()) return EquipmentCatalog.emptyEquipment()
        val bySlot = items.mapNotNull { item ->
            val obj = item as? JsonValue.Obj ?: return@mapNotNull null
            val slot = obj.str("slot") ?: return@mapNotNull null
            val attrBonuses = mutableMapOf<AttributeId, Int>()
            obj.obj("attributeBonuses")?.fields?.forEach { (key, value) ->
                val id = attributeId(key) ?: return@forEach
                attrBonuses[id] = when (value) {
                    is JsonValue.Num -> value.value.toInt()
                    else -> 0
                }
            }
            EquipmentItem(
                slot = slot,
                name = obj.str("name") ?: "",
                enabled = obj.bool("enabled") != false,
                baseStats = decodeStatMap(obj.obj("baseStats")),
                traits = decodeStatMap(obj.obj("traits")),
                attributeBonuses = attrBonuses,
                skillBonuses = decodeStatMap(obj.obj("skillBonuses")),
                conditionalEffects = decodeToggles(obj.arr("conditionalEffects")),
                notes = obj.str("notes") ?: "",
            )
        }.associateBy { it.slot }
        return EquipmentCatalog.emptyEquipment().map { template ->
            bySlot[template.slot] ?: template
        }
    }

    private fun decodeStatMap(obj: JsonValue.Obj?): Map<String, Double> {
        if (obj == null) return emptyMap()
        val out = mutableMapOf<String, Double>()
        obj.fields.forEach { (k, v) ->
            (v as? JsonValue.Num)?.let { out[k] = it.value }
        }
        return out
    }

    private fun encodeEquipment(items: List<EquipmentItem>, indent: String): String = buildString {
        append("[\n")
        items.forEachIndexed { i, item ->
            append(indent).append("    {\n")
            append(indent).append("      \"slot\": ").append(q(item.slot)).append(",\n")
            append(indent).append("      \"name\": ").append(q(item.name)).append(",\n")
            append(indent).append("      \"enabled\": ").append(item.enabled).append(",\n")
            append(indent).append("      \"notes\": ").append(q(item.notes)).append(",\n")
            append(indent).append("      \"baseStats\": ").append(encodeStatMap(item.baseStats, indent, "      ")).append(",\n")
            append(indent).append("      \"traits\": ").append(encodeStatMap(item.traits, indent, "      ")).append(",\n")
            append(indent).append("      \"skillBonuses\": ").append(encodeStatMap(item.skillBonuses, indent, "      ")).append(",\n")
            append(indent).append("      \"attributeBonuses\": {\n")
            item.attributeBonuses.entries.forEachIndexed { j, (k, v) ->
                append(indent).append("        \"${k.name.lowercase()}\": $v")
                if (j < item.attributeBonuses.size - 1) append(",")
                append("\n")
            }
            append(indent).append("      },\n")
            append(indent).append("      \"conditionalEffects\": ").append(encodeToggles(item.conditionalEffects, indent)).append("\n")
            append(indent).append("    }")
            if (i < items.lastIndex) append(",")
            append("\n")
        }
        append(indent).append("  ]")
    }

    private fun encodeStatMap(map: Map<String, Double>, linePrefix: String, entryPrefix: String): String = buildString {
        append("{\n")
        map.entries.forEachIndexed { i, (k, v) ->
            append(linePrefix).append(entryPrefix).append(q(k)).append(": ").append(v)
            if (i < map.size - 1) append(",")
            append("\n")
        }
        append(linePrefix).append("}")
    }

    private fun decodeThreshold(obj: JsonValue.Obj?): AttributeThreshold? {
        if (obj == null) return null
        val attrName = obj.str("attribute") ?: return null
        val attribute = attributeId(attrName) ?: return null
        val value = obj.long("value")?.toInt() ?: return null
        return AttributeThreshold(
            attribute = attribute,
            value = value,
            bonuses = decodeStatMap(obj.obj("bonuses")),
            source = obj.str("source") ?: "",
            confidence = decodeConfidence(obj.str("confidence")),
            notes = obj.str("notes") ?: "",
        )
    }

    private fun decodePerPoint(obj: JsonValue.Obj?): PerPointBonus? {
        if (obj == null) return null
        val attrName = obj.str("attribute") ?: return null
        val attribute = attributeId(attrName) ?: return null
        val statId = obj.str("statId") ?: return null
        val perPoint = obj.double("perPoint") ?: return null
        return PerPointBonus(
            attribute = attribute,
            statId = statId,
            perPoint = perPoint,
            source = obj.str("source") ?: "",
            confidence = decodeConfidence(obj.str("confidence")),
            notes = obj.str("notes") ?: "",
        )
    }

    private fun decodeConfidence(raw: String?): FormulaConfidence = when (raw?.lowercase()) {
        "confirmed" -> FormulaConfidence.Confirmed
        "community" -> FormulaConfidence.Community
        "assumption" -> FormulaConfidence.Assumption
        else -> FormulaConfidence.Unknown
    }

    private fun encodeThresholds(rows: List<AttributeThreshold>): String = buildString {
        append("[\n")
        rows.forEachIndexed { i, row ->
            append("    {\n")
            append("      \"attribute\": ").append(q(row.attribute.name.lowercase())).append(",\n")
            append("      \"value\": ${row.value},\n")
            append("      \"bonuses\": ").append(encodeStatMap(row.bonuses, "    ", "        ")).append(",\n")
            append("      \"source\": ").append(q(row.source)).append(",\n")
            append("      \"confidence\": ").append(q(row.confidence.name.lowercase())).append(",\n")
            append("      \"notes\": ").append(q(row.notes)).append("\n")
            append("    }")
            if (i < rows.lastIndex) append(",")
            append("\n")
        }
        append("  ]")
    }

    private fun encodePerPoint(rows: List<PerPointBonus>): String = buildString {
        append("[\n")
        rows.forEachIndexed { i, row ->
            append("    {\n")
            append("      \"attribute\": ").append(q(row.attribute.name.lowercase())).append(",\n")
            append("      \"statId\": ").append(q(row.statId)).append(",\n")
            append("      \"perPoint\": ${row.perPoint},\n")
            append("      \"source\": ").append(q(row.source)).append(",\n")
            append("      \"confidence\": ").append(q(row.confidence.name.lowercase())).append(",\n")
            append("      \"notes\": ").append(q(row.notes)).append("\n")
            append("    }")
            if (i < rows.lastIndex) append(",")
            append("\n")
        }
        append("  ]")
    }

    private fun encodeToggles(effects: List<ToggleEffect>, indent: String): String = buildString {
        append("[\n")
        effects.forEachIndexed { i, e ->
            append(indent).append("    {\n")
            append(indent).append("      \"id\": ").append(q(e.id)).append(",\n")
            append(indent).append("      \"label\": ").append(q(e.label)).append(",\n")
            append(indent).append("      \"enabled\": ").append(e.enabled).append(",\n")
            append(indent).append("      \"condition\": ").append(q(e.condition)).append(",\n")
            append(indent).append("      \"stats\": {")
            e.stats.entries.forEachIndexed { j, (k, v) ->
                if (j == 0) append("\n") else append(",\n")
                append(indent).append("        ").append(q(k)).append(": ").append(v)
            }
            if (e.stats.isNotEmpty()) append("\n").append(indent).append("      ")
            append("}\n")
            append(indent).append("    }")
            if (i < effects.lastIndex) append(",")
            append("\n")
        }
        append(indent).append("  ]")
    }

    private fun encodeOpponent(o: OpponentProfile, indent: String): String = buildString {
        append(indent).append("{\n")
        append(indent).append("  \"id\": ").append(q(o.id)).append(",\n")
        append(indent).append("  \"name\": ").append(q(o.name)).append(",\n")
        append(indent).append("  \"isExample\": ").append(o.isExample).append(",\n")
        append(indent).append("  \"exampleNote\": ").append(q(o.exampleNote)).append(",\n")
        append(indent).append("  \"profileKind\": ")
            .append(q(if (o.profileKind == OpponentProfileKind.UserObserved) "userObserved" else "illustrativeScenario"))
            .append(",\n")
        append(indent).append("  \"stats\": {\n")
        o.stats.entries.forEachIndexed { i, (k, v) ->
            append(indent).append("    ").append(q(k)).append(": ").append(v)
            if (i < o.stats.size - 1) append(",")
            append("\n")
        }
        append(indent).append("  }\n")
        append(indent).append("}")
    }

    private fun encodeCombat(c: CombatInputs): String = buildString {
        append("{\n")
        append("    \"mode\": ").append(q(modeSlug(c.mode))).append(",\n")
        append("    \"damageType\": ").append(q(damageSlug(c.damageType))).append(",\n")
        append("    \"facing\": ").append(q(facingSlug(c.facing))).append(",\n")
        append("    \"includePvpStats\": ").append(c.includePvpStats).append(",\n")
        append("    \"includeBossStats\": ").append(c.includeBossStats).append(",\n")
        append("    \"includeDirectional\": ").append(c.includeDirectional).append(",\n")
        append("    \"skillBaseCcChance\": ").append(c.skillBaseCcChance).append(",\n")
        append("    \"opponentContext\": ").append(q(contextSlug(c.opponentContext))).append("\n")
        append("  }")
    }

    private fun contextSlug(ctx: PvpOpponentContext): String = when (ctx) {
        PvpOpponentContext.Unknown -> "unknown"
        PvpOpponentContext.KnownDefender -> "knownDefender"
        PvpOpponentContext.ScenarioSimulation -> "scenarioSimulation"
    }

    private fun encodeDummySession(s: DummyTestSession, indent: String): String = buildString {
        append(indent).append("{\n")
        append(indent).append("  \"id\": ").append(q(s.id)).append(",\n")
        append(indent).append("  \"buildId\": ").append(q(s.buildId)).append(",\n")
        append(indent).append("  \"dummyType\": ").append(q(s.dummyType.name.lowercase())).append(",\n")
        append(indent).append("  \"weaponNotes\": ").append(q(s.weaponNotes)).append(",\n")
        append(indent).append("  \"skillRotation\": ").append(q(s.skillRotation)).append(",\n")
        append(indent).append("  \"buffsDebuffs\": ").append(q(s.buffsDebuffs)).append(",\n")
        append(indent).append("  \"rotationSec\": ").append(s.rotationSec).append(",\n")
        append(indent).append("  \"characterStatsSnapshot\": ").append(encodeDoubleMap(s.characterStatsSnapshot, indent)).append(",\n")
        append(indent).append("  \"damageValues\": ").append(s.damageValues.joinToString(prefix = "[", postfix = "]")).append(",\n")
        append(indent).append("  \"durationSec\": ").append(s.durationSec).append(",\n")
        append(indent).append("  \"totalDamage\": ").append(s.totalDamage).append(",\n")
        append(indent).append("  \"attackCount\": ").append(s.attackCount).append(",\n")
        append(indent).append("  \"criticalHits\": ").append(s.criticalHits).append(",\n")
        append(indent).append("  \"heavyAttacks\": ").append(s.heavyAttacks).append(",\n")
        append(indent).append("  \"glancingHits\": ").append(s.glancingHits).append(",\n")
        append(indent).append("  \"notes\": ").append(q(s.notes)).append("\n")
        append(indent).append("}")
    }

    private fun decodeDummySession(obj: JsonValue.Obj?): DummyTestSession? {
        if (obj == null) return null
        val type = when (obj.str("dummyType")?.lowercase()) {
            "powerfulpractice" -> DummyType.PowerfulPractice
            "other" -> DummyType.Other
            else -> DummyType.StandardPractice
        }
        val snapshot = mutableMapOf<String, Double>()
        obj.obj("characterStatsSnapshot")?.fields?.forEach { (k, v) ->
            (v as? JsonValue.Num)?.let { snapshot[k] = it.value }
        }
        val damages = obj.arr("damageValues").mapNotNull { (it as? JsonValue.Num)?.value }
        return DummyTestSession(
            id = obj.str("id") ?: "dummy",
            buildId = obj.str("buildId") ?: "",
            dummyType = type,
            weaponNotes = obj.str("weaponNotes") ?: "",
            characterStatsSnapshot = snapshot,
            skillRotation = obj.str("skillRotation") ?: "",
            buffsDebuffs = obj.str("buffsDebuffs") ?: "",
            durationSec = obj.double("durationSec") ?: 0.0,
            rotationSec = obj.double("rotationSec") ?: 0.0,
            totalDamage = obj.double("totalDamage") ?: 0.0,
            attackCount = obj.long("attackCount")?.toInt() ?: 0,
            criticalHits = obj.long("criticalHits")?.toInt() ?: 0,
            heavyAttacks = obj.long("heavyAttacks")?.toInt() ?: 0,
            glancingHits = obj.long("glancingHits")?.toInt() ?: 0,
            damageValues = damages,
            notes = obj.str("notes") ?: "",
        )
    }

    private fun encodeDoubleMap(map: Map<String, Double>, indent: String): String = buildString {
        append("{\n")
        map.entries.forEachIndexed { i, (k, v) ->
            append(indent).append("    ").append(q(k)).append(": ").append(v)
            if (i < map.size - 1) append(",")
            append("\n")
        }
        append(indent).append("  }")
    }

    private fun encodePvpObservation(s: PvpObservationSession, indent: String): String = buildString {
        append(indent).append("{\n")
        append(indent).append("  \"id\": ").append(q(s.id)).append(",\n")
        append(indent).append("  \"buildId\": ").append(q(s.buildId)).append(",\n")
        append(indent).append("  \"label\": ").append(q(s.label)).append(",\n")
        append(indent).append("  \"damageType\": ").append(q(s.damageType.name.lowercase())).append(",\n")
        append(indent).append("  \"attempts\": ").append(s.attempts).append(",\n")
        append(indent).append("  \"hits\": ").append(s.hits).append(",\n")
        append(indent).append("  \"criticalHits\": ").append(s.criticalHits).append(",\n")
        append(indent).append("  \"heavyAttacks\": ").append(s.heavyAttacks).append(",\n")
        append(indent).append("  \"glancingHits\": ").append(s.glancingHits).append(",\n")
        append(indent).append("  \"durationSec\": ").append(s.durationSec).append(",\n")
        append(indent).append("  \"damageValues\": ").append(s.damageValues.joinToString(prefix = "[", postfix = "]")).append(",\n")
        append(indent).append("  \"skillUsageNotes\": ").append(q(s.skillUsageNotes)).append(",\n")
        append(indent).append("  \"notes\": ").append(q(s.notes)).append("\n")
        append(indent).append("}")
    }

    private fun decodePvpObservation(obj: JsonValue.Obj?): PvpObservationSession? {
        if (obj == null) return null
        val damageType = when (obj.str("damageType")) {
            "ranged" -> DamageType.Ranged
            "magic" -> DamageType.Magic
            else -> DamageType.Melee
        }
        return PvpObservationSession(
            id = obj.str("id") ?: "pvp-obs",
            buildId = obj.str("buildId") ?: "",
            label = obj.str("label") ?: "Session",
            damageType = damageType,
            attempts = obj.long("attempts")?.toInt() ?: 0,
            hits = obj.long("hits")?.toInt() ?: 0,
            criticalHits = obj.long("criticalHits")?.toInt() ?: 0,
            heavyAttacks = obj.long("heavyAttacks")?.toInt() ?: 0,
            glancingHits = obj.long("glancingHits")?.toInt() ?: 0,
            durationSec = obj.double("durationSec") ?: 0.0,
            damageValues = obj.arr("damageValues").mapNotNull { (it as? JsonValue.Num)?.value },
            skillUsageNotes = obj.str("skillUsageNotes") ?: "",
            notes = obj.str("notes") ?: "",
        )
    }

    private fun attributeId(key: String): AttributeId? = when (key.lowercase()) {
        "strength" -> AttributeId.Strength
        "dexterity" -> AttributeId.Dexterity
        "wisdom" -> AttributeId.Wisdom
        "perception" -> AttributeId.Perception
        "fortitude" -> AttributeId.Fortitude
        else -> null
    }

    private fun modeSlug(mode: CombatMode): String = when (mode) {
        CombatMode.Pve -> "pve"
        CombatMode.OpenWorld -> "openWorld"
        CombatMode.Battlegrounds -> "battlegrounds"
        CombatMode.Arena -> "arena"
        CombatMode.GuildVsGuild -> "guildVsGuild"
        CombatMode.Siege -> "siege"
    }

    private fun encodeGapCap(cap: GapCap): String =
        "{\"max\":${cap.max},\"min\":${cap.min}}"

    private fun decodeGapCap(obj: JsonValue.Obj?): GapCap? {
        if (obj == null) return null
        val max = obj.double("max") ?: return null
        val min = obj.double("min") ?: return null
        return GapCap(max, min)
    }

    private fun encodeRuleset(r: CombatRulesetSnapshot, indent: String): String = buildString {
        append(indent).append("{\n")
        append(indent).append("  \"id\": ").append(q(r.id)).append(",\n")
        append(indent).append("  \"gameVersion\": ").append(q(r.gameVersion)).append(",\n")
        append(indent).append("  \"region\": ").append(q(r.region)).append(",\n")
        append(indent).append("  \"effectiveDate\": ").append(q(r.effectiveDate)).append(",\n")
        append(indent).append("  \"patchId\": ").append(q(r.patchId)).append(",\n")
        append(indent).append("  \"status\": ").append(q(r.status.label)).append(",\n")
        append(indent).append("  \"formulaConfigVersion\": ").append(q(r.formulaConfigVersion)).append(",\n")
        append(indent).append("  \"notes\": ").append(q(r.notes)).append(",\n")
        append(indent).append("  \"openWorldHitCap\": ").append(encodeGapCap(r.openWorldHitCap)).append(",\n")
        append(indent).append("  \"openWorldCritCap\": ").append(encodeGapCap(r.openWorldCritCap)).append(",\n")
        append(indent).append("  \"openWorldHeavyCap\": ").append(encodeGapCap(r.openWorldHeavyCap)).append(",\n")
        append(indent).append("  \"openWorldCcCap\": ").append(encodeGapCap(r.openWorldCcCap)).append(",\n")
        append(indent).append("  \"battlegroundsHitCap\": ").append(encodeGapCap(r.battlegroundsHitCap)).append(",\n")
        append(indent).append("  \"battlegroundsCritCap\": ").append(encodeGapCap(r.battlegroundsCritCap)).append(",\n")
        append(indent).append("  \"battlegroundsHeavyCap\": ").append(encodeGapCap(r.battlegroundsHeavyCap)).append(",\n")
        append(indent).append("  \"battlegroundsCcCap\": ").append(encodeGapCap(r.battlegroundsCcCap)).append(",\n")
        append(indent).append("  \"arenaHitCap\": ").append(encodeGapCap(r.arenaHitCap)).append(",\n")
        append(indent).append("  \"arenaCritCap\": ").append(encodeGapCap(r.arenaCritCap)).append(",\n")
        append(indent).append("  \"arenaHeavyCap\": ").append(encodeGapCap(r.arenaHeavyCap)).append(",\n")
        append(indent).append("  \"arenaCcCap\": ").append(encodeGapCap(r.arenaCcCap)).append(",\n")
        append(indent).append("  \"hitCurveK\": ").append(r.hitCurveK).append(",\n")
        append(indent).append("  \"ccCurveK\": ").append(r.ccCurveK).append(",\n")
        append(indent).append("  \"sdbDenominator\": ").append(r.sdbDenominator).append(",\n")
        append(indent).append("  \"sdrDenominator\": ").append(r.sdrDenominator).append(",\n")
        append(indent).append("  \"defenseMitigationK\": ").append(r.defenseMitigationK).append("\n")
        append(indent).append("}")
    }

    private fun decodeRuleset(obj: JsonValue.Obj?): CombatRulesetSnapshot? {
        if (obj == null) return null
        val id = obj.str("id") ?: return null
        fun cap(field: String, fallback: GapCap): GapCap =
            decodeGapCap(obj.obj(field)) ?: fallback
        val def = CombatRulesetRegistry.defaultRuleset()
        return CombatRulesetSnapshot(
            id = id,
            gameVersion = obj.str("gameVersion") ?: def.gameVersion,
            region = obj.str("region") ?: def.region,
            effectiveDate = obj.str("effectiveDate") ?: def.effectiveDate,
            patchId = obj.str("patchId") ?: def.patchId,
            status = RulesetStatus.entries.find { it.label == obj.str("status") } ?: RulesetStatus.ResearchPending,
            formulaConfigVersion = obj.str("formulaConfigVersion") ?: def.formulaConfigVersion,
            notes = obj.str("notes") ?: "",
            openWorldHitCap = cap("openWorldHitCap", def.openWorldHitCap),
            openWorldCritCap = cap("openWorldCritCap", def.openWorldCritCap),
            openWorldHeavyCap = cap("openWorldHeavyCap", def.openWorldHeavyCap),
            openWorldCcCap = cap("openWorldCcCap", def.openWorldCcCap),
            battlegroundsHitCap = cap("battlegroundsHitCap", def.battlegroundsHitCap),
            battlegroundsCritCap = cap("battlegroundsCritCap", def.battlegroundsCritCap),
            battlegroundsHeavyCap = cap("battlegroundsHeavyCap", def.battlegroundsHeavyCap),
            battlegroundsCcCap = cap("battlegroundsCcCap", def.battlegroundsCcCap),
            arenaHitCap = cap("arenaHitCap", def.arenaHitCap),
            arenaCritCap = cap("arenaCritCap", def.arenaCritCap),
            arenaHeavyCap = cap("arenaHeavyCap", def.arenaHeavyCap),
            arenaCcCap = cap("arenaCcCap", def.arenaCcCap),
            hitCurveK = obj.double("hitCurveK") ?: def.hitCurveK,
            ccCurveK = obj.double("ccCurveK") ?: def.ccCurveK,
            sdbDenominator = obj.double("sdbDenominator") ?: def.sdbDenominator,
            sdrDenominator = obj.double("sdrDenominator") ?: def.sdrDenominator,
            defenseMitigationK = obj.double("defenseMitigationK") ?: def.defenseMitigationK,
        )
    }

    private fun encodeDamageSkill(s: DamageSkillDefinition, indent: String): String = buildString {
        append(indent).append("{\n")
        append(indent).append("  \"id\": ").append(q(s.id)).append(",\n")
        append(indent).append("  \"name\": ").append(q(s.name)).append(",\n")
        append(indent).append("  \"weapon\": ").append(q(s.weapon)).append(",\n")
        append(indent).append("  \"baseDamage\": ").append(s.baseDamage).append(",\n")
        append(indent).append("  \"coefficient\": ").append(s.coefficient).append(",\n")
        append(indent).append("  \"hitCount\": ").append(s.hitCount).append(",\n")
        append(indent).append("  \"damageType\": ").append(q(damageSlug(s.damageType))).append(",\n")
        append(indent).append("  \"critEligible\": ").append(s.critEligible).append(",\n")
        append(indent).append("  \"heavyEligible\": ").append(s.heavyEligible).append(",\n")
        append(indent).append("  \"confidence\": ").append(q(s.confidence.name.lowercase())).append(",\n")
        append(indent).append("  \"notes\": ").append(q(s.notes)).append("\n")
        append(indent).append("}")
    }

    private fun decodeDamageSkill(obj: JsonValue.Obj?): DamageSkillDefinition? {
        if (obj == null) return null
        val id = obj.str("id") ?: return null
        val type = when (obj.str("damageType")) {
            "ranged" -> DamageType.Ranged
            "magic" -> DamageType.Magic
            else -> DamageType.Melee
        }
        val conf = when (obj.str("confidence")) {
            "confirmed" -> FormulaStatus.Confirmed
            "community" -> FormulaStatus.Community
            "estimated" -> FormulaStatus.Estimated
            else -> FormulaStatus.Unknown
        }
        return DamageSkillDefinition(
            id = id,
            name = obj.str("name") ?: id,
            weapon = obj.str("weapon") ?: WeaponFamily.Greatsword.label,
            baseDamage = obj.double("baseDamage") ?: 0.0,
            coefficient = obj.double("coefficient") ?: 1.0,
            hitCount = obj.long("hitCount")?.toInt() ?: 1,
            damageType = type,
            critEligible = obj.bool("critEligible") != false,
            heavyEligible = obj.bool("heavyEligible") != false,
            confidence = conf,
            notes = obj.str("notes") ?: "Experimental user parameters.",
        )
    }

    private fun encodeHistory(h: CombatHistoryEntry, indent: String): String = buildString {
        append(indent).append("{\n")
        append(indent).append("  \"id\": ").append(q(h.id)).append(",\n")
        append(indent).append("  \"recordedAt\": ").append(q(h.recordedAt)).append(",\n")
        append(indent).append("  \"label\": ").append(q(h.label)).append(",\n")
        append(indent).append("  \"buildId\": ").append(q(h.buildId)).append(",\n")
        append(indent).append("  \"opponentId\": ").append(h.opponentId?.let { q(it) } ?: "null").append(",\n")
        append(indent).append("  \"rulesetId\": ").append(q(h.rulesetId)).append(",\n")
        append(indent).append("  \"inputsSummary\": ").append(q(h.inputsSummary)).append(",\n")
        append(indent).append("  \"note\": ").append(q(h.note)).append("\n")
        append(indent).append("}")
    }

    private fun decodeHistory(obj: JsonValue.Obj?): CombatHistoryEntry? {
        if (obj == null) return null
        val id = obj.str("id") ?: return null
        return CombatHistoryEntry(
            id = id,
            recordedAt = obj.str("recordedAt") ?: "",
            label = obj.str("label") ?: "",
            buildId = obj.str("buildId") ?: "",
            opponentId = obj.str("opponentId"),
            rulesetId = obj.str("rulesetId") ?: CombatRulesetRegistry.DEFAULT_ID,
            inputsSummary = obj.str("inputsSummary") ?: "",
            note = obj.str("note") ?: "",
        )
    }

    private fun damageSlug(type: DamageType): String = type.name.lowercase()

    private fun facingSlug(facing: Facing): String = when (facing) {
        Facing.None -> "none"
        Facing.Front -> "front"
        Facing.Side -> "side"
        Facing.Back -> "back"
    }

    private fun q(value: String): String =
        "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""
}