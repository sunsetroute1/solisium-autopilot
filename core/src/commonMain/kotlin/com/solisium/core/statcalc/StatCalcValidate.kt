package com.solisium.core.statcalc

object StatCalcValidate {
    fun parseNumber(text: String): Double? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        return trimmed.toDoubleOrNull()
    }

    fun validateAttributes(attributes: Map<AttributeId, Int>): List<String> {
        val errors = mutableListOf<String>()
        for ((id, value) in attributes) {
            if (value < 0 || value > CombatFormulas.ATTRIBUTE_CAP) {
                errors += "${id.name} must be between 0 and ${CombatFormulas.ATTRIBUTE_CAP}."
            }
        }
        return errors
    }
}