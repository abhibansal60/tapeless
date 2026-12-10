package dev.abhibansal.tapeless

/** Lets one action through per [gapMs] and drops the rest. */
class Throttle(private val gapMs: Long) {
    private var last: Long? = null

    fun allow(nowMs: Long): Boolean {
        val l = last
        if (l != null && nowMs - l < gapMs) return false
        last = nowMs
        return true
    }
}
