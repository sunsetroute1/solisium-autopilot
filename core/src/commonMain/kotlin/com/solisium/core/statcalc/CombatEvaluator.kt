package com.solisium.core.statcalc

object CombatEvaluator {
    private fun typed(type: DamageType, suffix: String): String = when (type) {
        DamageType.Melee -> "melee$suffix"
        DamageType.Ranged -> "ranged$suffix"
        DamageType.Magic -> "magic$suffix"
    }

    private fun capitalize(type: DamageType): String = when (type) {
        DamageType.Melee -> "Melee"
        DamageType.Ranged -> "Ranged"
        DamageType.Magic -> "Magic"
    }

    data class EffectiveStat(val value: Double?, val estimated: Boolean, val notes: List<String>)

    fun effectiveOffense(
        breakdown: Map<String, StatBreakdown>,
        inputs: CombatInputs,
        kind: String,
    ): EffectiveStat {
        val type = inputs.damageType
        val notes = mutableListOf<String>()
        var estimated = false
        val baseId = when (kind) {
            "hit" -> typed(type, "HitChance")
            "crit" -> typed(type, "CriticalHitChance")
            else -> typed(type, "HeavyAttackChance")
        }
        var value = BuildAggregator.statValue(breakdown, baseId)
            ?: return EffectiveStat(null, false, listOf("$baseId is unknown"))

        if (inputs.includePvpStats && inputs.mode != CombatMode.Pve) {
            val pvpId = when (kind) {
                "hit" -> "pvp${capitalize(type)}HitChance"
                "crit" -> "pvp${capitalize(type)}CriticalHitChance"
                else -> "pvp${capitalize(type)}HeavyAttackChance"
            }
            value = addKnown(value, BuildAggregator.statValue(breakdown, pvpId))
            estimated = true
            notes += "PvP stats added under the estimated stacking assumption."
        }

        if (inputs.includeBossStats && inputs.mode == CombatMode.Pve) {
            val bossId = when (kind) {
                "hit" -> "boss${capitalize(type)}HitChance"
                "crit" -> "boss${capitalize(type)}CriticalHitChance"
                else -> "boss${capitalize(type)}HeavyAttackChance"
            }
            value = addKnown(value, BuildAggregator.statValue(breakdown, bossId))
            estimated = true
            notes += "Boss stats added under the estimated stacking assumption."
        }

        if (inputs.includeDirectional && inputs.facing != Facing.None) {
            val dirId = when (kind) {
                "hit" -> facingHit(inputs.facing)
                "crit" -> facingCrit(inputs.facing)
                else -> facingHeavy(inputs.facing)
            }
            if (dirId != null) {
                value = addKnown(value, BuildAggregator.statValue(breakdown, dirId))
                estimated = true
                notes += "Directional stats added under the estimated stacking assumption."
            }
        }

        return EffectiveStat(value, estimated, notes)
    }

    fun effectiveDefense(
        opponent: OpponentProfile,
        inputs: CombatInputs,
        kind: String,
    ): EffectiveStat {
        val type = inputs.damageType
        val notes = mutableListOf<String>()
        var estimated = false
        val id = when (kind) {
            "evasion" -> typed(type, "Evasion")
            "endurance" -> typed(type, "Endurance")
            "hae" -> typed(type, "HeavyAttackEvasion")
            "stunResist" -> "stunResistance"
            else -> "collisionResistance"
        }
        val raw = opponent.stats[id]
            ?: return EffectiveStat(null, false, listOf("Opponent $id is unknown"))
        var value = raw

        if (inputs.includePvpStats && inputs.mode != CombatMode.Pve &&
            kind != "stunResist" && kind != "collisionResist"
        ) {
            val pvpId = when (kind) {
                "evasion" -> "pvp${capitalize(type)}Evasion"
                "endurance" -> "pvp${capitalize(type)}Endurance"
                else -> "pvp${capitalize(type)}HeavyAttackEvasion"
            }
            value += opponent.stats[pvpId] ?: 0.0
            estimated = true
            notes += "Opponent PvP defensive stats added under the estimated stacking assumption."
        }

        if (inputs.includeDirectional && inputs.facing != Facing.None &&
            kind != "stunResist" && kind != "collisionResist"
        ) {
            val dirId = when (kind) {
                "evasion" -> facingEvasion(inputs.facing)
                "endurance" -> facingEndurance(inputs.facing)
                else -> facingHae(inputs.facing)
            }
            if (dirId != null) {
                value += opponent.stats[dirId] ?: 0.0
                estimated = true
                notes += "Opponent directional stats added under the estimated stacking assumption."
            }
        }

        return EffectiveStat(value, estimated, notes)
    }

    fun rawAttackerRatings(
        breakdown: Map<String, StatBreakdown>,
        inputs: CombatInputs,
        ruleset: CombatRulesetSnapshot = CombatRulesetRegistry.defaultRuleset(),
    ): List<ProbabilityResult> {
        val type = inputs.damageType
        val notes = listOf(
            "Character-sheet offensive ratings only. Effective PvP probabilities need opposing defensive ratings.",
        )
        fun stat(id: String, label: String, formulaId: String): ProbabilityResult {
            val value = BuildAggregator.statValue(breakdown, id)
            return ProbabilityResult(
                id = id,
                label = label,
                offense = value,
                defense = null,
                chance = null,
                unknown = value == null,
                estimated = inputs.includePvpStats || inputs.includeDirectional || inputs.includeBossStats,
                hypothetical = false,
                formulaId = formulaId,
                notes = notes,
                analysisKind = AnalysisKind.RawCharacterStatistics,
                rulesetId = ruleset.id,
                confidence = FormulaStatus.Confirmed,
                computationSteps = listOf("Sheet/equipment total only (defender unknown)."),
            )
        }
        return listOf(
            stat(typed(type, "HitChance"), "${capitalize(type)} Hit (sheet)", "hit-vs-evasion"),
            stat(typed(type, "CriticalHitChance"), "${capitalize(type)} Critical Hit (sheet)", "crit-vs-endurance"),
            stat(typed(type, "HeavyAttackChance"), "${capitalize(type)} Heavy Attack (sheet)", "heavy-vs-hae"),
        )
    }

    fun evaluateCombat(
        breakdown: Map<String, StatBreakdown>,
        opponent: OpponentProfile,
        inputs: CombatInputs,
        ruleset: CombatRulesetSnapshot = CombatRulesetRegistry.defaultRuleset(),
    ): List<ProbabilityResult> {
        if (inputs.opponentContext == PvpOpponentContext.Unknown) {
            return rawAttackerRatings(breakdown, inputs, ruleset)
        }
        val hypothetical = inputs.opponentContext == PvpOpponentContext.ScenarioSimulation ||
            opponent.profileKind == OpponentProfileKind.IllustrativeScenario
        val results = mutableListOf<ProbabilityResult>()
        val hitOff = effectiveOffense(breakdown, inputs, "hit")
        val evaDef = effectiveDefense(opponent, inputs, "evasion")
        val hitCap = CombatFormulas.capsFor(inputs.mode, CombatFormulas.PairKind.Hit, ruleset)
        results += probability(
            "hit", "${labelType(inputs.damageType)} Hit", hitOff, evaDef,
            if (hitOff.value != null && evaDef.value != null) {
                CombatFormulas.hitChance(hitOff.value, evaDef.value, hitCap, ruleset.hitCurveK)
            } else null,
            "hit-vs-evasion",
            ruleset = ruleset,
        )

        val critOff = effectiveOffense(breakdown, inputs, "crit")
        val endDef = effectiveDefense(opponent, inputs, "endurance")
        val critCap = CombatFormulas.capsFor(inputs.mode, CombatFormulas.PairKind.Crit, ruleset)
        results += probability(
            "crit", "${labelType(inputs.damageType)} Critical Hit", critOff, endDef,
            if (critOff.value != null && endDef.value != null) {
                CombatFormulas.critChance(critOff.value, endDef.value, critCap, ruleset.hitCurveK)
            } else null,
            "crit-vs-endurance",
            ruleset = ruleset,
        )
        results += probability(
            "glance", "${labelType(inputs.damageType)} Glancing (estimated)", endDef, critOff,
            if (critOff.value != null && endDef.value != null) {
                CombatFormulas.glanceChance(endDef.value, critOff.value, critCap)
            } else null,
            "glancing",
            forceEstimated = true,
            ruleset = ruleset,
        )

        val heavyOff = effectiveOffense(breakdown, inputs, "heavy")
        val haeDef = effectiveDefense(opponent, inputs, "hae")
        val heavyCap = CombatFormulas.capsFor(inputs.mode, CombatFormulas.PairKind.Heavy, ruleset)
        results += probability(
            "heavy", "${labelType(inputs.damageType)} Heavy Attack", heavyOff, haeDef,
            if (heavyOff.value != null && haeDef.value != null) {
                CombatFormulas.heavyAttackChance(heavyOff.value, haeDef.value, heavyCap, ruleset.hitCurveK)
            } else null,
            "heavy-vs-hae",
            ruleset = ruleset,
        )

        val stunChance = BuildAggregator.statValue(breakdown, "stunChance")
        val stunDef = effectiveDefense(opponent, inputs, "stunResist")
        val ccCap = CombatFormulas.capsFor(inputs.mode, CombatFormulas.PairKind.Cc, ruleset)
        results += probability(
            "stun", "Stun land chance",
            EffectiveStat(stunChance, false, emptyList()), stunDef,
            if (stunChance != null && stunDef.value != null) {
                CombatFormulas.ccLandChance(stunChance, stunDef.value, inputs.skillBaseCcChance, ccCap, ruleset.ccCurveK)
            } else null,
            "stun-vs-resist",
            ruleset = ruleset,
        )

        val collisionChance = BuildAggregator.statValue(breakdown, "collisionChance")
        val collisionDef = effectiveDefense(opponent, inputs, "collisionResist")
        results += probability(
            "collision", "Collision land chance",
            EffectiveStat(collisionChance, false, emptyList()), collisionDef,
            if (collisionChance != null && collisionDef.value != null) {
                CombatFormulas.ccLandChance(collisionChance, collisionDef.value, inputs.skillBaseCcChance, ccCap, ruleset.ccCurveK)
            } else null,
            "collision-vs-resist",
            ruleset = ruleset,
        )

        return results.map {
            val kind = if (hypothetical) AnalysisKind.HypotheticalSimulation else AnalysisKind.CalculatedCombatProbability
            it.copy(
                hypothetical = hypothetical || it.hypothetical,
                analysisKind = kind,
                rulesetId = ruleset.id,
            )
        }
    }

    fun allTypeCombat(
        breakdown: Map<String, StatBreakdown>,
        opponent: OpponentProfile,
        inputs: CombatInputs,
        ruleset: CombatRulesetSnapshot = CombatRulesetRegistry.defaultRuleset(),
    ): Map<DamageType, List<ProbabilityResult>> = mapOf(
        DamageType.Melee to evaluateCombat(breakdown, opponent, inputs.copy(damageType = DamageType.Melee), ruleset),
        DamageType.Ranged to evaluateCombat(breakdown, opponent, inputs.copy(damageType = DamageType.Ranged), ruleset),
        DamageType.Magic to evaluateCombat(breakdown, opponent, inputs.copy(damageType = DamageType.Magic), ruleset),
    )

    private fun probability(
        id: String,
        label: String,
        offense: EffectiveStat,
        defense: EffectiveStat,
        chance: Double?,
        formulaId: String,
        forceEstimated: Boolean = false,
        ruleset: CombatRulesetSnapshot = CombatRulesetRegistry.defaultRuleset(),
    ): ProbabilityResult {
        val unknown = offense.value == null || defense.value == null || chance == null
        val formula = StatCalcFormulaConfig.formulas.find { it.id == formulaId }
        return ProbabilityResult(
            id = id,
            label = label,
            offense = offense.value,
            defense = defense.value,
            chance = chance,
            unknown = unknown,
            estimated = forceEstimated || offense.estimated || defense.estimated,
            hypothetical = false,
            formulaId = formulaId,
            notes = offense.notes + defense.notes,
            rulesetId = ruleset.id,
            confidence = formula?.status ?: FormulaStatus.Unknown,
            computationSteps = listOf(
                "offense=${offense.value}",
                "defense=${defense.value}",
                "ruleset=${ruleset.id}",
                "formula=$formulaId",
            ),
        )
    }

    private fun addKnown(base: Double, extra: Double?): Double = base + (extra ?: 0.0)

    private fun labelType(type: DamageType): String = capitalize(type)

    private fun facingHit(facing: Facing): String? = when (facing) {
        Facing.Front -> "frontHitChance"
        Facing.Side -> "sideHitChance"
        Facing.Back -> "backHitChance"
        Facing.None -> null
    }

    private fun facingCrit(facing: Facing): String? = when (facing) {
        Facing.Front -> "frontCriticalHitChance"
        Facing.Side -> "sideCriticalHitChance"
        Facing.Back -> "backCriticalHitChance"
        Facing.None -> null
    }

    private fun facingHeavy(facing: Facing): String? = when (facing) {
        Facing.Front -> "frontHeavyAttackChance"
        Facing.Side -> "sideHeavyAttackChance"
        Facing.Back -> "backHeavyAttackChance"
        Facing.None -> null
    }

    private fun facingEvasion(facing: Facing): String? = when (facing) {
        Facing.Front -> "frontEvasion"
        Facing.Side -> "sideEvasion"
        Facing.Back -> "backEvasion"
        Facing.None -> null
    }

    private fun facingEndurance(facing: Facing): String? = when (facing) {
        Facing.Front -> "frontEndurance"
        Facing.Side -> "sideEndurance"
        Facing.Back -> "backEndurance"
        Facing.None -> null
    }

    private fun facingHae(facing: Facing): String? = when (facing) {
        Facing.Front -> "frontHeavyAttackEvasion"
        Facing.Side -> "sideHeavyAttackEvasion"
        Facing.Back -> "backHeavyAttackEvasion"
        Facing.None -> null
    }
}