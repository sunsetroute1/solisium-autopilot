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
        append("  ]\n")
        append("}\n")
    }

    private fun decode(text: String): StatCalcSavedState {
        val root = JsonParser.parse(text).asObj()
        val version = root.long("version")?.toInt() ?: 1
        val builds = root.arr("builds").map { decodeBuild(it.asObj()) }
        val opponents = root.arr("opponents").map { decodeOpponent(it.asObj()) }
        return StatCalcSavedState(
            version = version,
            builds = builds.ifEmpty { StatCalcPresets.defaultBuilds() },
            opponents = opponents.ifEmpty { StatCalcPresets.defaultOpponents() },
            activeBuildId = root.str("activeBuildId") ?: builds.first().id,
            compareBuildId = root.str("compareBuildId"),
            activeOpponentId = root.str("activeOpponentId") ?: opponents.first().id,
            combat = root.obj("combat")?.let { decodeCombat(it) } ?: StatCalcPresets.defaultCombatInputs(),
        )
    }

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
            equipment = emptyList(),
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
        return OpponentProfile(
            id = obj.str("id") ?: "opponent",
            name = obj.str("name") ?: "Opponent",
            isExample = obj.bool("isExample") == true,
            exampleNote = obj.str("exampleNote") ?: "",
            stats = stats,
        )
    }

    private fun decodeCombat(obj: JsonValue.Obj): CombatInputs = CombatInputs(
        mode = when (obj.str("mode")) {
            "pve" -> CombatMode.Pve
            "battlegrounds" -> CombatMode.Battlegrounds
            "arena" -> CombatMode.Arena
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
        val sheetEntries = build.sheetStats.entries.filter { it.value != null }.toList()
        sheetEntries.forEachIndexed { i, (k, v) ->
            append(indent).append("    ").append(q(k)).append(": ").append(v)
            if (i < sheetEntries.lastIndex) append(",")
            append("\n")
        }
        append(indent).append("  },\n")
        append(indent).append("  \"passives\": ").append(encodeToggles(build.passives, indent)).append(",\n")
        append(indent).append("  \"buffs\": ").append(encodeToggles(build.buffs, indent)).append("\n")
        append(indent).append("}")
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
        append("    \"skillBaseCcChance\": ").append(c.skillBaseCcChance).append("\n")
        append("  }")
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