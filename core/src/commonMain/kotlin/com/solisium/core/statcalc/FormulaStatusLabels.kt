package com.solisium.core.statcalc

object FormulaStatusLabels {
    fun badgeText(status: FormulaStatus): String = when (status) {
        FormulaStatus.Confirmed -> "Confirmed"
        FormulaStatus.Community -> "Community"
        FormulaStatus.Estimated -> "Estimated"
        FormulaStatus.Unknown -> "Unknown"
    }

    fun paletteKey(status: FormulaStatus): String = when (status) {
        FormulaStatus.Confirmed -> "confirmed"
        FormulaStatus.Community -> "community"
        FormulaStatus.Estimated -> "estimated"
        FormulaStatus.Unknown -> "unknown"
    }
}