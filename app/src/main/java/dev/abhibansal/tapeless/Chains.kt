package dev.abhibansal.tapeless

/** Finished chains plus the one being drawn. Immutable; [P] is the point type. */
data class Chains<P>(val done: List<List<P>> = emptyList(), val active: List<P> = emptyList()) {
    fun add(p: P) = copy(active = active + p)

    /** A chain needs two points; a lone point is dropped. */
    fun finish() =
        if (active.size >= 2) copy(done = done + listOf(active), active = emptyList()) else copy(active = emptyList())

    fun undo(): Chains<P> = when {
        active.isNotEmpty() -> copy(active = active.dropLast(1))
        done.isNotEmpty() -> copy(done = done.dropLast(1), active = done.last().dropLast(1))
        else -> this
    }

    fun clear() = Chains<P>()

    /** A new surface point ([existing] null) or any earlier point except the one just placed. */
    fun canPlace(existing: P?) = existing == null || existing != active.lastOrNull()

    val all: List<List<P>> get() = if (active.isEmpty()) done else done + listOf(active)
}
