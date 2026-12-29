package com.example

import com.example.data.media.QueueEngine
import com.example.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QueueEngineTest {

    private fun song(id: String) = Song(id = id, title = id, uriString = "file:///$id")

    private fun ids(engine: QueueEngine) = engine.activeSongs.map { it.id }
    private fun originalIds(engine: QueueEngine) = engine.originalSongs.map { it.id }

    @Test
    fun `same song queued twice stays two entries`() {
        val engine = QueueEngine(Random(1))
        engine.load(listOf(song("a"), song("b"), song("a")), startIndex = 0, shuffle = true)

        assertEquals(3, engine.activeItems.size)
        assertEquals(2, engine.activeItems.count { it.song.id == "a" })
        assertEquals(
            3,
            engine.activeItems.map { it.queueItemId }.distinct().size
        )
        // The chosen copy plays first; the other copy is still queued behind it.
        assertEquals("a", engine.activeSongs.first().id)
        assertEquals(listOf("a", "b", "a"), originalIds(engine))
    }

    @Test
    fun `play next survives turning shuffle off`() {
        val engine = QueueEngine(Random(2))
        engine.load(listOf(song("a"), song("b"), song("c")), startIndex = 0, shuffle = true)

        val (_, insertIndex) = engine.playNext(song("x"))
        assertEquals(1, insertIndex)
        assertEquals("x", ids(engine)[1])

        engine.setShuffle(false)
        assertEquals(listOf("a", "x", "b", "c"), ids(engine))
        assertEquals(0, engine.currentIndex)
    }

    @Test
    fun `remove while shuffled does not come back when shuffle turns off`() {
        val engine = QueueEngine(Random(3))
        engine.load(
            listOf(song("a"), song("b"), song("c"), song("d")),
            startIndex = 0,
            shuffle = true
        )
        val removedId = engine.activeSongs[2].id
        val removed = engine.removeAt(2)

        assertEquals(removedId, removed?.song?.id)
        engine.setShuffle(false)
        assertEquals(3, engine.activeItems.size)
        assertTrue(removedId !in ids(engine))
    }

    @Test
    fun `move while shuffled is mirrored into the unshuffled order`() {
        val engine = QueueEngine(Random(4))
        engine.load(
            listOf(song("a"), song("b"), song("c"), song("d"), song("e")),
            startIndex = 0,
            shuffle = false
        )
        engine.setShuffle(true)
        val before = ids(engine)
        val movedId = before[3]

        assertTrue(engine.move(fromActive = 3, toActive = 1))
        assertEquals(movedId, ids(engine)[1])

        engine.setShuffle(false)
        // The moved song now sits right after the playing song in the plain order too.
        assertEquals("a", ids(engine)[0])
        assertEquals(movedId, ids(engine)[1])
        assertEquals(5, engine.activeItems.size)
    }

    @Test
    fun `add to queue appends to both orders`() {
        val engine = QueueEngine(Random(5))
        engine.load(listOf(song("a"), song("b")), startIndex = 0, shuffle = true)
        engine.addToQueue(song("z"))

        assertEquals("z", ids(engine).last())
        engine.setShuffle(false)
        assertEquals(listOf("a", "b", "z"), ids(engine))
    }

    @Test
    fun `current and earlier entries cannot be removed or moved`() {
        val engine = QueueEngine(Random(6))
        engine.load(listOf(song("a"), song("b"), song("c")), startIndex = 1, shuffle = false)

        assertNull(engine.removeAt(1))
        assertNull(engine.removeAt(0))
        assertEquals(false, engine.move(fromActive = 2, toActive = 1))
        assertEquals(listOf("a", "b", "c"), ids(engine))
    }

    @Test
    fun `shuffle keeps heard songs and current in place`() {
        val engine = QueueEngine(Random(7))
        engine.load(
            listOf(song("a"), song("b"), song("c"), song("d"), song("e")),
            startIndex = 2,
            shuffle = false
        )
        engine.setShuffle(true)

        assertEquals(listOf("a", "b", "c"), ids(engine).subList(0, 3))
        assertEquals(2, engine.currentIndex)
        assertEquals(setOf("d", "e"), ids(engine).subList(3, 5).toSet())

        engine.setShuffle(false)
        assertEquals(listOf("a", "b", "c", "d", "e"), ids(engine))
        assertEquals(2, engine.currentIndex)
    }

    @Test
    fun `removing a deleted song drops every upcoming copy only`() {
        val engine = QueueEngine(Random(8))
        engine.load(
            listOf(song("a"), song("x"), song("b"), song("x")),
            startIndex = 0,
            shuffle = false
        )
        val removedIndexes = engine.removeUpcomingSong("x")

        assertEquals(listOf(3, 1), removedIndexes)
        assertEquals(listOf("a", "b"), ids(engine))
        assertEquals(listOf("a", "b"), originalIds(engine))
    }

    @Test
    fun `playing a queued song without a playlist jumps to it and keeps the queue`() {
        val engine = QueueEngine(Random(9))
        engine.load(listOf(song("a"), song("b"), song("c")), startIndex = 0, shuffle = false)
        val beforeIds = engine.activeItems.map { it.queueItemId }

        engine.playSong(song("c"), playlist = null, shuffle = false)

        assertEquals(2, engine.currentIndex)
        assertEquals(beforeIds, engine.activeItems.map { it.queueItemId })
        assertNotEquals(beforeIds[0], engine.currentItemId)
    }
}
