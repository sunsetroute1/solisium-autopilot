package com.solisium.core.statcalc

/** Compare manually entered PvP observations with formula predictions. */
object PvpEmpiricalValidation {
    private const val MIN_SAMPLE = 30

    fun compare(
        predicted: List<ProbabilityResult>,
        observation: PvpObservationSession,
    ): List<PvpValidationRow> {
        val attempts = observation.attempts.coerceAtLeast(0)
        val hits = observation.hits.coerceIn(0, attempts)
        val sufficientAttempts = attempts >= MIN_SAMPLE
        val sufficientHits = hits >= MIN_SAMPLE

        val hitPredicted = predicted.find { it.id == "hit" }?.chance
        val critPredicted = predicted.find { it.id == "crit" }?.chance
        val heavyPredicted = predicted.find { it.id == "heavy" }?.chance

        val hitObserved = if (attempts > 0) hits.toDouble() / attempts else null
        val critObserved = if (hits > 0) observation.criticalHits.toDouble() / hits else null
        val heavyObserved = if (hits > 0) observation.heavyAttacks.toDouble() / hits else null

        val defenseNote =
            "Observed rates do not infer an opponent's defensive statistics; small samples are indicative only."

        val critSuccesses = observation.criticalHits.coerceIn(0, hits)
        val heavySuccesses = observation.heavyAttacks.coerceIn(0, hits)
        val glancingSuccesses = observation.glancingHits.coerceIn(0, hits)

        return listOf(
            row("Hit chance", hitPredicted, hitObserved, hits, attempts, sufficientAttempts, defenseNote),
            row(
                "Critical hit (of hits)",
                critPredicted,
                critObserved,
                critSuccesses,
                hits,
                sufficientHits,
                "Per successful hit. $defenseNote",
            ),
            row(
                "Heavy attack (of hits)",
                heavyPredicted,
                heavyObserved,
                heavySuccesses,
                hits,
                sufficientHits,
                "Per successful hit. $defenseNote",
            ),
            row(
                "Glancing (of hits)",
                null,
                if (hits > 0) glancingSuccesses.toDouble() / hits else null,
                glancingSuccesses,
                hits,
                sufficientHits,
                "No separate glancing prediction without Endurance context. $defenseNote",
            ),
        )
    }

    private fun row(
        metric: String,
        predicted: Double?,
        observed: Double?,
        successes: Int,
        trials: Int,
        sufficient: Boolean,
        extra: String,
    ): PvpValidationRow {
        val (low, high) = if (observed != null && trials > 0) {
            wilsonInterval(successes, trials)
        } else {
            null to null
        }
        val note = buildString {
            if (!sufficient) append("Sample size $trials is below $MIN_SAMPLE; treat as indicative only. ")
            append(extra)
        }.trim()
        return PvpValidationRow(metric, predicted, observed, low, high, trials, sufficient, note)
    }

    /** Wilson score interval for a binomial proportion (95% default). */
    fun wilsonInterval(successes: Int, trials: Int, z: Double = 1.96): Pair<Double, Double> {
        if (trials <= 0) return 0.0 to 0.0
        val n = trials.toDouble()
        val p = successes / n
        val z2 = z * z
        val denom = 1 + z2 / n
        val center = (p + z2 / (2 * n)) / denom
        val margin = z * kotlin.math.sqrt((p * (1 - p) + z2 / (4 * n)) / n) / denom
        return (center - margin).coerceIn(0.0, 1.0) to (center + margin).coerceIn(0.0, 1.0)
    }
}