package com.solisium.core.statcalc

/** Dummy training sessions — observed damage only; never used for PvP probability. */
object DummyTesting {
    fun analyze(session: DummyTestSession): DummyTestMetrics {
        val attacks = session.attackCount.coerceAtLeast(0)
        val duration = session.durationSec.coerceAtLeast(0.0)
        if (attacks == 0 || duration <= 0) {
            return DummyTestMetrics(null, null, null, null, null, null)
        }
        val dps = session.totalDamage / duration
        val avgHit = session.totalDamage / attacks
        val critFreq = session.criticalHits.toDouble() / attacks
        val heavyFreq = session.heavyAttacks.toDouble() / attacks
        val glanceFreq = session.glancingHits.toDouble() / attacks
        val aps = attacks / duration
        return DummyTestMetrics(dps, avgHit, critFreq, heavyFreq, glanceFreq, aps)
    }
}