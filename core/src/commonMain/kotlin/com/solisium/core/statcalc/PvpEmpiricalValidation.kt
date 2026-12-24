package com.solisium.core.statcalc

/** Compare manually entered PvP observations with formula predictions. */
object PvpEmpiricalValidation {
    private const val MIN_SAMPLE = 30

    fun compare(
        predicted: List<ProbabilityResult>,
        observation: PvpObservationSession,
    ): List<PvpValidationRow> {
        val attempts = observation.attempts.coerceAtLeast(0)
        val hits = observation.hits.coerceAtMost(attempts)
        val sufficient = attempts >= MIN_SAMPLE
        val hitPredicted = predicted.find { it.id == "hit" }?.chance
        val critPredicted = predicted.find { it.id == "crit" }?.chance
        val heavyPredicted = predicted.find { it.id == "heavy" }?.chance

        val hitObserved = if (attempts > 0) hits.toDouble() / attempts else null
        val critObserved = if (hits > 0) observation.criticalHits.toDouble() / hits else null
        val heavyObserved = if (hits > 0) observation.heavyAttacks.toDouble() / hits else null

        return listOf(
            row("Hit chance", hitPredicted, hitObserved, attempts, sufficient),
            row(
                "Critical hit (of hits)",
                critPredicted,
                critObserved,
                hits,
                hits >= MIN_SAMPLE,
                "Observed crit rate is per successful hit, not per attempt.",
            ),
            row(
                "Heavy attack (of hits)",
                heavyPredicted,
                heavyObserved,
                hits,
                hits >= MIN_SAMPLE,
                "Observed heavy rate is per successful hit.",
            ),
        )
    }

    private fun row(
        metric: String,
        predicted: Double?,
        observed: Double?,
        n: Int,
        sufficient: Boolean,
        extra: String = "",
    ): PvpValidationRow {
        val note = buildString {
            if (!sufficient) append("Sample size $n is below $MIN_SAMPLE; treat as indicative only. ")
            if (extra.isNotEmpty()) append(extra)
        }.trim()
        return PvpValidationRow(metric, predicted, observed, n, sufficient, note)
    }
}