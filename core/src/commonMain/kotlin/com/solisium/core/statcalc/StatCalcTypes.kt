package com.solisium.core.statcalc

enum class FormulaConfidence { Confirmed, Community, Assumption, Unknown }

enum class FormulaStatus { Confirmed, Community, Estimated, Unknown }

enum class CombatMode { Pve, OpenWorld, Battlegrounds, Arena }

enum class DamageType { Melee, Ranged, Magic }

enum class Facing { None, Front, Side, Back }

enum class AggregationMode { Sheet, Equipment }

enum class AttributeId {
    Strength, Dexterity, Wisdom, Perception, Fortitude,
}

enum class BuildPreset { Predator, Gladiator, Custom }

data class GapCap(val max: Double, val min: Double)

data class FormulaRecord(
    val id: String,
    val name: String,
    val equation: String,
    val appliesTo: String,
    val source: String,
    val dateVerified: String,
    val status: FormulaStatus,
    val limitations: String,
)

data class AttributeThreshold(
    val attribute: AttributeId,
    val value: Int,
    val bonuses: Map<String, Double>,
    val source: String,
    val confidence: FormulaConfidence,
    val notes: String,
)

data class PerPointBonus(
    val attribute: AttributeId,
    val statId: String,
    val perPoint: Double,
    val source: String,
    val confidence: FormulaConfidence,
    val notes: String,
)

data class StatContribution(
    val source: String,
    val label: String,
    val value: Double,
)

data class StatBreakdown(
    val statId: String,
    val total: Double?,
    val unknown: Boolean,
    val contributions: List<StatContribution>,
)

data class EquipmentItem(
    val slot: String,
    val name: String,
    val enabled: Boolean,
    val baseStats: Map<String, Double>,
    val traits: Map<String, Double>,
    val attributeBonuses: Map<AttributeId, Int> = emptyMap(),
    val skillBonuses: Map<String, Double>,
    val conditionalEffects: List<ToggleEffect> = emptyList(),
    val notes: String = "",
)

data class ToggleEffect(
    val id: String,
    val label: String,
    val enabled: Boolean,
    val stats: Map<String, Double>,
    val condition: String = "",
)

data class CharacterBuild(
    val id: String,
    val name: String,
    val preset: BuildPreset,
    val isExample: Boolean,
    val exampleNote: String,
    val aggregationMode: AggregationMode,
    val characterName: String,
    val attributes: Map<AttributeId, Int>,
    val sheetStats: Map<String, Double?>,
    val equipment: List<EquipmentItem>,
    val passives: List<ToggleEffect>,
    val buffs: List<ToggleEffect>,
    val applyAttributeContributions: Boolean,
    val notes: String,
)

data class OpponentProfile(
    val id: String,
    val name: String,
    val isExample: Boolean,
    val exampleNote: String,
    val stats: Map<String, Double>,
)

data class CombatInputs(
    val mode: CombatMode,
    val damageType: DamageType,
    val facing: Facing,
    val includePvpStats: Boolean,
    val includeBossStats: Boolean,
    val includeDirectional: Boolean,
    val skillBaseCcChance: Double,
)

data class ProbabilityResult(
    val id: String,
    val label: String,
    val offense: Double?,
    val defense: Double?,
    val chance: Double?,
    val unknown: Boolean,
    val estimated: Boolean,
    val formulaId: String,
    val notes: List<String>,
)

data class CompareRow(
    val statId: String,
    val label: String,
    val left: Double?,
    val right: Double?,
    val delta: Double?,
)

data class BuildComparison(
    val attributes: List<CompareRow>,
    val stats: List<CompareRow>,
    val leftCombat: List<ProbabilityResult>,
    val rightCombat: List<ProbabilityResult>,
    val implications: List<String>,
)

data class StatCalcSavedState(
    val version: Int,
    val builds: List<CharacterBuild>,
    val opponents: List<OpponentProfile>,
    val activeBuildId: String,
    val compareBuildId: String?,
    val activeOpponentId: String,
    val combat: CombatInputs,
    val thresholds: List<AttributeThreshold>,
    val perPoint: List<PerPointBonus>,
)