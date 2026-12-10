package dev.abhibansal.tapeless

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChainsTest {
    private fun chains(vararg ops: String): Chains<String> =
        ops.fold(Chains()) { c, op ->
            when (op) {
                "finish" -> c.finish()
                "undo" -> c.undo()
                "clear" -> c.clear()
                else -> c.add(op)
            }
        }

    @Test fun addBuildsActiveChain() {
        val c = chains("a", "b")
        assertEquals(listOf("a", "b"), c.active)
        assertEquals(listOf(listOf("a", "b")), c.all)
    }

    @Test fun finishMovesChainToDoneAndNextAddStartsNew() {
        val c = chains("a", "b", "finish", "c")
        assertEquals(listOf(listOf("a", "b")), c.done)
        assertEquals(listOf(listOf("a", "b"), listOf("c")), c.all)
    }

    @Test fun finishDropsLonePoint() {
        assertEquals(emptyList<List<String>>(), chains("a", "finish").all)
    }

    @Test fun undoRemovesLastPoint() {
        assertEquals(listOf(listOf("a")), chains("a", "b", "undo").all)
        assertEquals(emptyList<List<String>>(), chains("a", "undo").all)
    }

    @Test fun undoAcrossFinishedChainReopensIt() {
        val c = chains("a", "b", "c", "finish", "undo")
        assertEquals(listOf(listOf("a", "b")), c.all)
        assertEquals(listOf("a", "b"), c.active)
        assertEquals(emptyList<List<String>>(), c.done)
        assertEquals(listOf(listOf("a", "b", "d")), c.add("d").all)
    }

    @Test fun undoOnlyTouchesLastChain() {
        val c = chains("a", "b", "finish", "c", "d", "finish", "undo")
        assertEquals(listOf(listOf("a", "b"), listOf("c")), c.all)
    }

    @Test fun undoOnEmptyAndClear() {
        assertEquals(emptyList<List<String>>(), chains("undo").all)
        assertEquals(emptyList<List<String>>(), chains("a", "b", "finish", "c", "clear").all)
    }

    // Regression: the first point of every chain was refused (null !== null), so + never placed anything.
    @Test fun aNewSurfacePointCanAlwaysBePlaced() {
        assertTrue(chains().canPlace(null))
        assertTrue(chains("a", "b", "finish").canPlace(null))
        assertTrue(chains("a").canPlace(null))
    }

    @Test fun snappingOnlyRefusesThePointJustPlaced() {
        assertFalse(chains("a", "b").canPlace("b"))
        assertTrue(chains("a", "b").canPlace("a")) // closing a loop
        assertTrue(chains("a", "b", "finish").canPlace("b")) // starting a new chain from an old point
    }
}
