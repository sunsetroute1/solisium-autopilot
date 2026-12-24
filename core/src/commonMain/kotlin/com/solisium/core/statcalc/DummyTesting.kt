package com.solisium.core.statcalc

/** Dummy training sessions — observed damage only; never used for PvP probability. */
object DummyTesting {
    private const val BUCKET_SIZE = 500.0

    fun analyze(session: DummyTestSession): DummyTestMetrics {
        val attacks = session.attackCount.coerceAtLeast(0)
        val duration = session.durationSec.coerceAtLeast(0.0)
        val hits = session.damageValues
        val minD = hits.minOrNull()
        val maxD = hits.maxOrNull()
        val distribution = if (hits.isEmpty()) {
            emptyMap()
        } else {
            hits.groupingBy { bucketLabel(it) }.eachCount()
        }
        if (attacks == 0 || duration <= 0) {
            return DummyTestMetrics(
                null, null, minD, maxD, null, null, null, null, null, distribution,
            )
        }
        val totalFromHits = if (hits.isNotEmpty()) hits.sum() else session.totalDamage
        val dps = totalFromHits / duration
        val avgHit = totalFromHits / attacks.coerceAtLeast(1)
        val critFreq = session.criticalHits.toDouble() / attacks
        val heavyFreq = session.heavyAttacks.toDouble() / attacks
        val glanceFreq = session.glancingHits.toDouble() / attacks
        val aps = attacks / duration
        val rotSec = session.rotationSec.coerceAtLeast(0.0)
        val dpr = if (rotSec > 0) totalFromHits / (duration / rotSec) else null
        return DummyTestMetrics(
            dps = dps,
            avgDamagePerHit = avgHit,
            minDamage = minD,
            maxDamage = maxD,
            critFrequency = critFreq,
            heavyFrequency = heavyFreq,
            glanceFrequency = glanceFreq,
            attacksPerSecond = aps,
            damagePerRotation = dpr,
            damageDistribution = distribution,
        )
    }

    private fun bucketLabel(value: Double): String {
        val low = (kotlin.math.floor(value / BUCKET_SIZE) * BUCKET_SIZE).toInt()
        val high = low + BUCKET_SIZE.toInt() - 1
        return "$low-$high"
    }
}