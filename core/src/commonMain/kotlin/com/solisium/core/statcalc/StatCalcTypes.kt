package com.solisium.core.statcalc

enum class FormulaConfidence { Confirmed, Community, Assumption, Unknown }

enum class FormulaStatus { Confirmed, Community, Estimated, Unknown }

enum class CombatMode { Pve, OpenWorld, Battlegrounds, Arena }

/** How defender stats are supplied for PvP probability (never mix with dummy testing). */
enum class PvpOpponentContext {
    /** Defender stats unknown — show attacker ratings only. */
    Unknown,
    /** User-entered defender stats from a known opponent or guildmate sheet. */
    KnownDefender,
    /** Illustrative scenario profile — probabilities are hypothetical. */
    ScenarioSimulation,
}

enum class OpponentProfileKind {
    IllustrativeScenario,
    UserObserved,
}

enum class DummyType(val label: String) {
    StandardPractice("Standard practice dummy"),
    PowerfulPractice("Powerful practice dummy"),
    Other("Other"),
}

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
    val requiredInputs: String,
    val output: String,
    val appliesTo: String,
    val applicableModes: String,
    val knownExceptions: String,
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
    val profileKind: OpponentProfileKind = OpponentProfileKind.IllustrativeScenario,
)

data class CombatInputs(
    val mode: CombatMode,
    val damageType: DamageType,
    val facing: Facing,
    val includePvpStats: Boolean,
    val includeBossStats: Boolean,
    val includeDirectional: Boolean,
    val skillBaseCcChance: Double,
    val opponentContext: PvpOpponentContext = PvpOpponentContext.Unknown,
)

data class ProbabilityResult(
    val id: String,
    val label: String,
    val offense: Double?,
    val defense: Double?,
    val chance: Double?,
    val unknown: Boolean,
    val estimated: Boolean,
    val hypothetical: Boolean = false,
    val formulaId: String,
    val notes: List<String>,
)

data class DummyTestSession(
    val id: String,
    val buildId: String,
    val dummyType: DummyType,
    val weaponNotes: String,
    val characterStatsSnapshot: Map<String, Double>,
    val skillRotation: String,
    val buffsDebuffs: String,
    val durationSec: Double,
    val rotationSec: Double,
    val totalDamage: Double,
    val attackCount: Int,
    val criticalHits: Int,
    val heavyAttacks: Int,
    val glancingHits: Int,
    val damageValues: List<Double>,
    val notes: String,
)

data class DummyTestMetrics(
    val dps: Double?,
    val avgDamagePerHit: Double?,
    val minDamage: Double?,
    val maxDamage: Double?,
    val critFrequency: Double?,
    val heavyFrequency: Double?,
    val glanceFrequency: Double?,
    val attacksPerSecond: Double?,
    val damagePerRotation: Double?,
    /** Histogram bucket label to hit count (e.g. "0-999" to 12). */
    val damageDistribution: Map<String, Int>,
)

data class PvpObservationSession(
    val id: String,
    val buildId: String,
    val label: String,
    val damageType: DamageType,
    val attempts: Int,
    val hits: Int,
    val criticalHits: Int,
    val heavyAttacks: Int,
    val glancingHits: Int,
    val durationSec: Double,
    val damageValues: List<Double>,
    val skillUsageNotes: String,
    val notes: String,
)

data class PvpValidationRow(
    val metric: String,
    val predicted: Double?,
    val observed: Double?,
    val observedCiLow: Double?,
    val observedCiHigh: Double?,
    val observations: Int,
    val sufficientSample: Boolean,
    val note: String,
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
    val equipmentSourceDeltas: List<CompareRow>,
    val leftCombat: List<ProbabilityResult>,
    val rightCombat: List<ProbabilityResult>,
    val implications: List<String>,
    val survivabilityNotes: List<String>,
    val dummyNotes: List<String>,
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
    val dummySessions: List<DummyTestSession> = emptyList(),
    val pvpObservations: List<PvpObservationSession> = emptyList(),
)