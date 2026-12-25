package com.solisium.core.statcalc

object StatCalcPresets {
    fun defaultCombatInputs(): CombatInputs = CombatInputs(
        mode = CombatMode.OpenWorld,
        damageType = DamageType.Melee,
        facing = Facing.None,
        includePvpStats = true,
        includeBossStats = false,
        includeDirectional = false,
        skillBaseCcChance = 0.7,
    )

    fun defaultBuilds(): List<CharacterBuild> =
        listOf(createPredatorBuild(), createGladiatorBuild(), createCustomBuild())

    fun defaultOpponents(): List<OpponentProfile> = listOf(
        opponent("low-endurance", "Low Endurance", mapOf(
            "meleeEndurance" to 600.0, "rangedEndurance" to 600.0, "magicEndurance" to 600.0,
        )),
        opponent("high-endurance", "High Endurance", mapOf(
            "meleeEndurance" to 2500.0, "rangedEndurance" to 2500.0, "magicEndurance" to 2500.0,
        )),
        opponent("high-evasion", "High Evasion", mapOf(
            "meleeEvasion" to 2200.0, "rangedEvasion" to 2200.0, "magicEvasion" to 2200.0,
        )),
        opponent("high-hae", "High Heavy Attack Evasion", mapOf(
            "meleeHeavyAttackEvasion" to 900.0,
            "rangedHeavyAttackEvasion" to 900.0,
            "magicHeavyAttackEvasion" to 900.0,
        )),
        opponent("balanced-pvp", "Balanced PvP", mapOf(
            "meleeEvasion" to 1200.0, "rangedEvasion" to 1100.0, "magicEvasion" to 1100.0,
            "meleeEndurance" to 1600.0, "rangedEndurance" to 1500.0, "magicEndurance" to 1500.0,
            "meleeHeavyAttackEvasion" to 350.0, "rangedHeavyAttackEvasion" to 350.0, "magicHeavyAttackEvasion" to 350.0,
            "stunResistance" to 500.0, "collisionResistance" to 500.0,
        )),
        opponent("high-hit-dps", "High Hit DPS", mapOf(
            "meleeEvasion" to 400.0, "rangedEvasion" to 400.0, "magicEvasion" to 400.0,
            "meleeEndurance" to 900.0, "rangedEndurance" to 900.0, "magicEndurance" to 900.0,
            "meleeHeavyAttackEvasion" to 80.0, "rangedHeavyAttackEvasion" to 80.0, "magicHeavyAttackEvasion" to 80.0,
        )),
    )

    fun freshState(): StatCalcSavedState {
        val builds = defaultBuilds()
        val opponents = defaultOpponents()
        return StatCalcSavedState(
            version = 4,
            builds = builds,
            opponents = opponents,
            activeBuildId = builds.first().id,
            compareBuildId = builds.getOrNull(1)?.id,
            activeOpponentId = opponents[4].id,
            combat = defaultCombatInputs(),
            thresholds = StatCalcFormulaConfig.defaultThresholds,
            perPoint = StatCalcFormulaConfig.defaultPerPoint,
            dummySessions = emptyList(),
            pvpObservations = emptyList(),
            activeRulesetId = CombatRulesetRegistry.DEFAULT_ID,
            customRulesets = emptyList(),
            combatHistory = emptyList(),
            damageSkills = emptyList(),
            damageSimulation = DamageSimulationConfig(),
        )
    }

    fun createPredatorBuild(): CharacterBuild {
        val sheet = predatorSheetStats()
        return CharacterBuild(
            id = "predator-morgan",
            name = "Predator — Morgan sheet",
            preset = BuildPreset.Predator,
            isExample = true,
            exampleNote =
                "Loaded from Morgan's Dec 23, 2026 character sheet. Values are final sheet totals, not a per-item breakdown. " +
                "Ranged Heavy Attack Chance 880 and Ranged Heavy Attack Evasion 565 were confirmed by Morgan.",
            aggregationMode = AggregationMode.Sheet,
            characterName = "Daredevils on Thin Ice",
            attributes = mapOf(
                AttributeId.Strength to 107,
                AttributeId.Dexterity to 110,
                AttributeId.Wisdom to 36,
                AttributeId.Perception to 73,
                AttributeId.Fortitude to 18,
            ),
            sheetStats = sheet,
            equipment = EquipmentCatalog.emptyEquipment(),
            passives = listOf(
                ToggleEffect(
                    id = "dexterous-power",
                    label = "Dexterous Power (Daggers mastery)",
                    enabled = false,
                    stats = mapOf(
                        "meleeEvasion" to 66.0, "rangedEvasion" to 66.0, "magicEvasion" to 66.0,
                        "criticalDamage" to 4.4,
                    ),
                    condition = "Wiki: All Evasion +66 when Strength >= 80; Critical Damage +4.4% when Dexterity >= 80.",
                ),
                ToggleEffect(
                    id = "coup-de-grace",
                    label = "Coup de Grace",
                    enabled = false,
                    stats = mapOf("meleeCriticalHitChance" to 150.0),
                    condition = "Wiki: Attack skill Critical Hit Chance +150. Conditional, off by default.",
                ),
            ),
            buffs = emptyList(),
            applyAttributeContributions = false,
            notes = "Sheet mode uses imported totals. Equipment slots are empty because the screenshots do not show a per-item breakdown.",
        )
    }

    private fun predatorSheetStats(): Map<String, Double?> {
        val base = SheetStatCatalog.emptySheetStats().toMutableMap()
        val values = mapOf(
            "combatPower" to 9375.0,
            "combatPowerBadge" to 83.0,
            "statPointsRemaining" to 0.0,
            "mainDamageMin" to 421.0, "mainDamageMax" to 943.0,
            "offhandDamageMin" to 415.0, "offhandDamageMax" to 917.0,
            "attackSpeedSeconds" to 0.408, "rangeMeters" to 4.29, "blockChance" to 35.5,
            "maxHealth" to 39719.0, "maxMana" to 12125.0, "maxStamina" to 130.0,
            "healthRegen" to 3440.425, "manaRegen" to 1177.25, "staminaRegen" to 44.72,
            "manaCostEfficiency" to 44.15, "movementSpeed" to 832.0,
            "cooldownSpeed" to 66.8, "attackSpeedPct" to 89.8, "rangePct" to 11.5,
            "potionHealing" to 61.64, "amitoiHealing" to 545.0,
            "meleeDefense" to 4086.0, "rangedDefense" to 4238.0, "magicDefense" to 3472.0,
            "meleeHitChance" to 1798.9, "rangedHitChance" to 1708.4, "magicHitChance" to 1708.4,
            "meleeCriticalHitChance" to 2880.5, "rangedCriticalHitChance" to 2678.0, "magicCriticalHitChance" to 2678.0,
            "meleeHeavyAttackChance" to 896.0, "rangedHeavyAttackChance" to 880.0, "magicHeavyAttackChance" to 880.0,
            "meleeEvasion" to 1032.0, "rangedEvasion" to 704.0, "magicEvasion" to 752.0,
            "meleeEndurance" to 429.0, "rangedEndurance" to 429.0, "magicEndurance" to 429.0,
            "meleeHeavyAttackEvasion" to 475.0, "rangedHeavyAttackEvasion" to 565.0, "magicHeavyAttackEvasion" to 475.0,
            "weakenChance" to 565.0, "weakenResistance" to 446.7,
            "stunChance" to 575.0, "stunResistance" to 332.4,
            "petrificationChance" to 515.0, "petrificationResistance" to 336.7,
            "sleepChance" to 515.0, "sleepResistance" to 402.7,
            "silenceChance" to 515.0, "silenceResistance" to 354.7,
            "fearChance" to 515.0, "fearResistance" to 306.7,
            "bindChance" to 535.0, "bindResistance" to 343.2,
            "collisionChance" to 835.0, "collisionResistance" to 528.9,
            "skillDamageBoost" to 505.0, "skillDamageResistance" to 362.0,
            "bonusDamage" to 58.0, "damageReduction" to 186.0,
            "criticalDamage" to 44.0, "criticalDamageResistance" to 1.6,
            "heavyAttackDamage" to 102.5, "buffDuration" to 84.8, "debuffDuration" to -38.72,
            "blockChancePenetration" to 5.0,
            "backHitChance" to 280.0, "sideEvasion" to 233.0, "backEvasion" to 310.0,
            "frontCriticalHitChance" to 120.0, "backCriticalHitChance" to 160.0,
            "frontHeavyAttackEvasion" to 233.0, "backHeavyAttackChance" to 160.0,
            "bossMeleeCriticalHitChance" to 50.0, "bossRangedCriticalHitChance" to 50.0, "bossMagicCriticalHitChance" to 50.0,
            "bossMeleeHeavyAttackChance" to 50.0, "bossRangedHeavyAttackChance" to 50.0, "bossMagicHeavyAttackChance" to 50.0,
            "bossBonusDamage" to 15.0, "bossDamageReduction" to 15.0,
            "pvpMeleeCriticalHitChance" to 10.0, "pvpRangedCriticalHitChance" to 10.0, "pvpMagicCriticalHitChance" to 10.0,
            "pvpMeleeEndurance" to 11.0, "pvpRangedEndurance" to 11.0, "pvpMagicEndurance" to 11.0,
            "pvpMeleeHitChance" to 11.0, "pvpRangedHitChance" to 11.0, "pvpMagicHitChance" to 11.0,
            "pvpMeleeEvasion" to 15.0, "pvpRangedEvasion" to 15.0, "pvpMagicEvasion" to 15.0,
            "pvpMeleeHeavyAttackChance" to 10.0, "pvpRangedHeavyAttackChance" to 10.0, "pvpMagicHeavyAttackChance" to 10.0,
            "pvpMeleeHeavyAttackEvasion" to 10.0, "pvpRangedHeavyAttackEvasion" to 10.0, "pvpMagicHeavyAttackEvasion" to 10.0,
            "pvpDamageReceived" to -10.0,
        )
        base.putAll(values)
        return base
    }

    private fun createGladiatorBuild(): CharacterBuild {
        val sheet = SheetStatCatalog.emptySheetStats().toMutableMap()
        val values = mapOf(
            "maxHealth" to 48000.0, "cooldownSpeed" to 55.0, "attackSpeedPct" to 70.0,
            "meleeDefense" to 4700.0, "rangedDefense" to 5200.0, "magicDefense" to 4200.0,
            "meleeHitChance" to 2400.0, "rangedHitChance" to 2100.0, "magicHitChance" to 2100.0,
            "meleeCriticalHitChance" to 2200.0, "rangedCriticalHitChance" to 2000.0, "magicCriticalHitChance" to 2000.0,
            "meleeHeavyAttackChance" to 1100.0, "rangedHeavyAttackChance" to 700.0, "magicHeavyAttackChance" to 650.0,
            "meleeEvasion" to 500.0, "rangedEvasion" to 450.0, "magicEvasion" to 450.0,
            "meleeEndurance" to 1600.0, "rangedEndurance" to 1500.0, "magicEndurance" to 1500.0,
            "meleeHeavyAttackEvasion" to 200.0, "rangedHeavyAttackEvasion" to 200.0, "magicHeavyAttackEvasion" to 200.0,
            "stunChance" to 620.0, "stunResistance" to 400.0,
            "collisionChance" to 700.0, "collisionResistance" to 450.0,
            "skillDamageBoost" to 420.0, "skillDamageResistance" to 380.0,
            "bonusDamage" to 40.0, "damageReduction" to 60.0,
            "criticalDamage" to 40.0, "heavyAttackDamage" to 110.0,
        )
        sheet.putAll(values)
        return CharacterBuild(
            id = "gladiator-example",
            name = "Gladiator example",
            preset = BuildPreset.Gladiator,
            isExample = true,
            exampleNote = "Illustrative Gladiator (Greatsword + Spear) sheet. These numbers are examples, not a live character capture.",
            aggregationMode = AggregationMode.Sheet,
            characterName = "Example Gladiator",
            attributes = mapOf(
                AttributeId.Strength to 80,
                AttributeId.Dexterity to 50,
                AttributeId.Wisdom to 40,
                AttributeId.Perception to 60,
                AttributeId.Fortitude to 50,
            ),
            sheetStats = sheet,
            equipment = EquipmentCatalog.emptyEquipment(),
            passives = listOf(
                ToggleEffect(
                    id = "perception-balance",
                    label = "Perception Balance",
                    enabled = false,
                    stats = mapOf("stunChance" to 110.0, "collisionChance" to 110.0),
                    condition = "Wiki: Perception 70+ grants Stun and Collision Hit Chance +110.",
                ),
            ),
            buffs = emptyList(),
            applyAttributeContributions = false,
            notes = "Example build. Edit every value.",
        )
    }

    private fun createCustomBuild(): CharacterBuild = CharacterBuild(
        id = "custom-build",
        name = "Custom",
        preset = BuildPreset.Custom,
        isExample = false,
        exampleNote = "",
        aggregationMode = AggregationMode.Equipment,
        characterName = "Custom",
        attributes = AttributeId.entries.associateWith { 10 },
        sheetStats = SheetStatCatalog.emptySheetStats(),
        equipment = EquipmentCatalog.emptyEquipment(),
        passives = emptyList(),
        buffs = emptyList(),
        applyAttributeContributions = true,
        notes = "Starts empty. Enter equipment, attributes, passives, and buffs.",
    )

    private fun opponent(id: String, name: String, overrides: Map<String, Double>): OpponentProfile {
        val defaults = mapOf(
            "meleeEvasion" to 800.0, "rangedEvasion" to 800.0, "magicEvasion" to 800.0,
            "meleeEndurance" to 1200.0, "rangedEndurance" to 1200.0, "magicEndurance" to 1200.0,
            "meleeHeavyAttackEvasion" to 200.0, "rangedHeavyAttackEvasion" to 200.0, "magicHeavyAttackEvasion" to 200.0,
            "stunResistance" to 400.0, "collisionResistance" to 400.0,
        )
        return OpponentProfile(
            id = id,
            name = name,
            isExample = true,
            exampleNote = "Illustrative scenario profile — not a population average or official archetype.",
            stats = defaults + overrides,
            profileKind = OpponentProfileKind.IllustrativeScenario,
        )
    }
}