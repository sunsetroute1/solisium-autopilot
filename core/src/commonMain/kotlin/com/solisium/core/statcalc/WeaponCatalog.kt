package com.solisium.core.statcalc

/** Data-only weapon families — no baked-in skill damage. */
object WeaponCatalog {
    fun all(): List<WeaponFamily> = WeaponFamily.entries

    fun defaultDamageType(weapon: WeaponFamily): DamageType = when (weapon) {
        WeaponFamily.Greatsword, WeaponFamily.Spear, WeaponFamily.Gauntlets, WeaponFamily.Daggers ->
            DamageType.Melee
        WeaponFamily.Crossbow, WeaponFamily.Longbow -> DamageType.Ranged
        WeaponFamily.Staff, WeaponFamily.Wand -> DamageType.Magic
    }
}