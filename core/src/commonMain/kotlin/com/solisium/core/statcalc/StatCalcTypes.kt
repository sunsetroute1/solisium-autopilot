package com.solisium.core.statcalc

enum class FormulaConfidence { Confirmed, Community, Assumption, Unknown }

enum class FormulaStatus { Confirmed, Community, Estimated, Unknown }

enum class CombatMode {
    Pve,
    /** General open-world PvP */
    OpenWorld,
    Battlegrounds,
    Arena,
    /** Caps mirror Open World until independently verified (research-pending). */
    GuildVsGuild,
    /** Caps mirror Open World until independently verified (research-pending). */
    Siege,
}

/** What a combat-analysis output represents — never mix kinds in one display row. */
enum class AnalysisKind {
    RawCharacterStatistics,
    CalculatedCombatProbability,
    DummyTestResult,
    PvpObservation,
    HypotheticalSimulation,
    DamageSimulation,
    OptimizationSuggestion,
}

enum class RulesetStatus(val label: String) {
    ResearchPending("research-pending"),
    CommunityVerified("community-verified"),
    OfficialVerified("official-verified"),
    Archived("archived"),
}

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

/**
 * Optional overrides for experimental damage simulation. When null, sheet totals are used when present.
 */
data class DamageSimulationConfig(
    val critDamageDealtPct: Double? = null,
    val critDamageResistPct: Double? = null,
    val heavyDamageDealtPct: Double? = null,
    val heavyDamageResistPct: Double? = null,
    val useSheetDamageBonuses: Boolean = true,
)

data class ResolvedDamageMultipliers(
    val critDamage: Double?,
    val heavyDamage: Double?,
    val critSourced: Boolean,
    val heavySourced: Boolean,
    val notes: List<String>,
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
    val analysisKind: AnalysisKind = AnalysisKind.CalculatedCombatProbability,
    val rulesetId: String? = null,
    val confidence: FormulaStatus = FormulaStatus.Unknown,
    val computationSteps: List<String> = emptyList(),
)

/** Immutable ruleset snapshot — registered append-only in persistence. */
data class CombatRulesetSnapshot(
    val id: String,
    val gameVersion: String,
    val region: String,
    val effectiveDate: String,
    val patchId: String,
    val status: RulesetStatus,
    val formulaConfigVersion: String,
    val notes: String,
    val openWorldHitCap: GapCap,
    val openWorldCritCap: GapCap,
    val openWorldHeavyCap: GapCap,
    val openWorldCcCap: GapCap,
    val battlegroundsHitCap: GapCap,
    val battlegroundsCritCap: GapCap,
    val battlegroundsHeavyCap: GapCap,
    val battlegroundsCcCap: GapCap,
    val arenaHitCap: GapCap,
    val arenaCritCap: GapCap,
    val arenaHeavyCap: GapCap,
    val arenaCcCap: GapCap,
    val hitCurveK: Double = 1000.0,
    val ccCurveK: Double = 250.0,
    val sdbDenominator: Double = 1000.0,
    val sdrDenominator: Double = 700.0,
    val defenseMitigationK: Double = 2500.0,
)

enum class WeaponFamily(val label: String) {
    Greatsword("Greatsword"),
    Spear("Spear"),
    Gauntlets("Gauntlets"),
    Daggers("Daggers"),
    Crossbow("Crossbow"),
    Longbow("Longbow"),
    Staff("Staff"),
    Wand("Wand"),
}

data class PvpMatchupResult(
    val attackerBuildId: String,
    val defenderProfileId: String?,
    val context: PvpOpponentContext,
    val mode: CombatMode,
    val damageType: DamageType,
    val rulesetId: String,
    val probabilities: List<ProbabilityResult>,
    val attackerOnly: Boolean,
)

data class DamageSkillDefinition(
    val id: String,
    val name: String,
    val weapon: String,
    val baseDamage: Double,
    val coefficient: Double,
    val hitCount: Int,
    val damageType: DamageType,
    val critEligible: Boolean,
    val heavyEligible: Boolean,
    val confidence: FormulaStatus,
    val notes: String,
)

data class DamageSimulationLine(
    val skillId: String,
    val skillName: String,
    val expectedDamagePerCast: Double?,
    val confidence: FormulaStatus,
    val steps: List<String>,
    val rawInputsOnly: Boolean = false,
)

data class DamageSimulationResult(
    val rulesetId: String,
    val lines: List<DamageSimulationLine>,
    val totalExpectedPerRotation: Double?,
    val analysisKind: AnalysisKind = AnalysisKind.DamageSimulation,
    val defenderRequired: Boolean = false,
)

data class RatingExchangeResult(
    val exchangeId: String,
    val label: String,
    val hitChanceBefore: Double,
    val hitChanceAfter: Double,
    val critChanceBefore: Double,
    val critChanceAfter: Double,
    val heavyChanceBefore: Double,
    val heavyChanceAfter: Double,
    val opponentCritVsYouBefore: Double? = null,
    val opponentCritVsYouAfter: Double? = null,
    val glanceVsYouBefore: Double? = null,
    val glanceVsYouAfter: Double? = null,
    val note: String,
    val estimated: Boolean,
    val analysisKind: AnalysisKind = AnalysisKind.OptimizationSuggestion,
)

data class RulesetDiffRow(
    val field: String,
    val previousFormula: String,
    val newFormula: String,
    val previousOutput: String,
    val newOutput: String,
    val difference: String,
    val source: String,
    val verificationStatus: String,
)

data class CombatHistoryEntry(
    val id: String,
    val recordedAt: String,
    val label: String,
    val buildId: String,
    val opponentId: String?,
    val rulesetId: String,
    val inputsSummary: String,
    val note: String,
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
    val activeRulesetId: String = "global-na-2026-12",
    /** User-registered rulesets only; built-ins ship in code and are never overwritten. */
    val customRulesets: List<CombatRulesetSnapshot> = emptyList(),
    val combatHistory: List<CombatHistoryEntry> = emptyList(),
    /** User-configured experimental damage skills (no official base values). */
    val damageSkills: List<DamageSkillDefinition> = emptyList(),
    val damageSimulation: DamageSimulationConfig = DamageSimulationConfig(),
)