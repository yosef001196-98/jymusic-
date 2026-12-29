package com.example.data.media

import com.example.data.model.Song
import kotlin.random.Random

/**
 * One place in the queue. The same [Song] can be queued more than once, so a queue
 * entry needs an identity of its own: removing or moving "the second copy" must not
 * touch the first one just because both copies share a song id.
 */
data class QueueItem(
    val queueItemId: Long,
    val song: Song
)

/**
 * The queue as two orders over the same entries:
 *
 *  - [originalItems]: the order the user sees with shuffle off.
 *  - [activeItems]: the order that is actually playing.
 *
 * Every edit (add, play-next, remove, move) is applied to both orders, so turning
 * shuffle off never resurrects a removed song, drops a play-next song, or undoes a
 * move the user made while shuffle was on. Pure Kotlin, no Android, so the rules
 * above are unit tested directly.
 */
class QueueEngine(private val random: Random = Random.Default) {

    private var nextItemId = 1L

    var originalItems: List<QueueItem> = emptyList()
        private set
    var activeItems: List<QueueItem> = emptyList()
        private set
    var currentItemId: Long? = null
        private set
    var shuffle: Boolean = false
        private set

    val activeSongs: List<Song> get() = activeItems.map { it.song }
    val originalSongs: List<Song> get() = originalItems.map { it.song }
    val isEmpty: Boolean get() = activeItems.isEmpty()

    /** Position of the playing entry in [activeItems], or -1 when nothing is loaded. */
    val currentIndex: Int
        get() = activeItems.indexOfFirst { it.queueItemId == currentItemId }

    val currentItem: QueueItem?
        get() = activeItems.firstOrNull { it.queueItemId == currentItemId }

    private fun newItem(song: Song): QueueItem = QueueItem(nextItemId++, song)

    /**
     * Loads [songs] as a fresh queue and makes [startIndex] (in the given order) the
     * playing entry. With shuffle on, the chosen song plays first and every other
     * entry, duplicates included, is shuffled behind it.
     */
    fun load(songs: List<Song>, startIndex: Int, shuffle: Boolean) {
        val items = songs.map { newItem(it) }
        originalItems = items
        this.shuffle = shuffle
        if (items.isEmpty()) {
            activeItems = emptyList()
            currentItemId = null
            return
        }
        val start = items[startIndex.coerceIn(0, items.lastIndex)]
        currentItemId = start.queueItemId
        activeItems = if (shuffle) {
            listOf(start) + items.filter { it.queueItemId != start.queueItemId }.shuffled(random)
        } else {
            items
        }
    }

    /**
     * Starts [song] from [playlist] when one is given. Without a playlist, a song
     * that is already queued is jumped to (first copy) and the queue is kept; a song
     * that is not queued replaces the queue with itself.
     */
    fun playSong(song: Song, playlist: List<Song>?, shuffle: Boolean) {
        if (!playlist.isNullOrEmpty()) {
            val startIndex = playlist.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
            load(playlist, startIndex, shuffle)
            return
        }
        val existing = activeItems.firstOrNull { it.song.id == song.id }
        if (existing != null) {
            currentItemId = existing.queueItemId
            this.shuffle = shuffle
        } else {
            load(listOf(song), 0, shuffle)
        }
    }

    /** Restores a saved queue in its saved (playing) order, paused at [index]. */
    fun restore(queue: List<Song>, index: Int) {
        load(queue, index, shuffle = false)
    }

    /** Follows the player when a track ends or the user skips on a headset. */
    fun setCurrentIndex(index: Int) {
        activeItems.getOrNull(index)?.let { currentItemId = it.queueItemId }
    }

    /**
     * Turns shuffle on or off. Turning it on keeps everything up to and including the
     * playing song where it is and shuffles only what is still to come, the way
     * Spotify does. Turning it off returns to [originalItems] with the playing entry
     * still current, wherever it sits in that order.
     */
    fun setShuffle(enabled: Boolean) {
        if (enabled == shuffle) return
        shuffle = enabled
        if (activeItems.isEmpty()) return
        activeItems = if (enabled) {
            val index = currentIndex.coerceAtLeast(0)
            val heard = activeItems.subList(0, index + 1)
            val upcoming = activeItems.subList(index + 1, activeItems.size)
            heard + upcoming.shuffled(random)
        } else {
            originalItems
        }
    }

    /** Appends to the end of both orders. Returns the new entry. */
    fun addToQueue(song: Song): QueueItem {
        val item = newItem(song)
        originalItems = originalItems + item
        activeItems = activeItems + item
        if (currentItemId == null) currentItemId = item.queueItemId
        return item
    }

    /**
     * Inserts [song] right after the playing entry in both orders, so it is next
     * with shuffle on and still next after the current song with shuffle off.
     * Returns the entry and its index in [activeItems].
     */
    fun playNext(song: Song): Pair<QueueItem, Int> {
        val item = newItem(song)
        if (activeItems.isEmpty()) {
            originalItems = listOf(item)
            activeItems = listOf(item)
            currentItemId = item.queueItemId
            return item to 0
        }
        val activeInsert = (currentIndex + 1).coerceIn(0, activeItems.size)
        activeItems = activeItems.toMutableList().apply { add(activeInsert, item) }
        val originalCurrent = originalItems.indexOfFirst { it.queueItemId == currentItemId }
        val originalInsert = (originalCurrent + 1).coerceIn(0, originalItems.size)
        originalItems = originalItems.toMutableList().apply { add(originalInsert, item) }
        return item to activeInsert
    }

    /**
     * Removes the upcoming entry at [activeIndex] from both orders. The playing
     * entry and anything before it cannot be removed here. Returns the removed
     * entry, or null when the index is not removable.
     */
    fun removeAt(activeIndex: Int): QueueItem? {
        if (activeIndex !in activeItems.indices) return null
        if (activeIndex <= currentIndex) return null
        val removed = activeItems[activeIndex]
        activeItems = activeItems.filter { it.queueItemId != removed.queueItemId }
        originalItems = originalItems.filter { it.queueItemId != removed.queueItemId }
        return removed
    }

    /**
     * Moves an upcoming entry within the playing order and mirrors the move into
     * the unshuffled order next to the same neighbour, so the move survives
     * turning shuffle off instead of snapping back.
     */
    fun move(fromActive: Int, toActive: Int): Boolean {
        val current = currentIndex
        if (fromActive !in activeItems.indices || toActive !in activeItems.indices) return false
        if (fromActive == toActive || fromActive <= current || toActive <= current) return false

        val reordered = activeItems.toMutableList()
        val moved = reordered.removeAt(fromActive)
        reordered.add(toActive, moved)
        activeItems = reordered

        // Mirror into the original order: sit after the entry that now precedes it
        // in the playing order (or before the following one at the very front).
        val withoutMoved = originalItems.filter { it.queueItemId != moved.queueItemId }
            .toMutableList()
        val predecessor = reordered.getOrNull(toActive - 1)
        val successor = reordered.getOrNull(toActive + 1)
        val insertAt = when {
            predecessor != null -> {
                val at = withoutMoved.indexOfFirst { it.queueItemId == predecessor.queueItemId }
                if (at >= 0) at + 1 else withoutMoved.size
            }
            successor != null -> {
                val at = withoutMoved.indexOfFirst { it.queueItemId == successor.queueItemId }
                if (at >= 0) at else 0
            }
            else -> withoutMoved.size
        }
        withoutMoved.add(insertAt.coerceIn(0, withoutMoved.size), moved)
        originalItems = withoutMoved
        return true
    }

    /**
     * Drops every upcoming copy of [songId] (for example a deleted file), newest
     * first so earlier indexes stay valid for the player. Returns the removed
     * active indexes in descending order.
     */
    fun removeUpcomingSong(songId: String): List<Int> {
        val current = currentIndex
        val indexes = activeItems.indices
            .filter { it > current && activeItems[it].song.id == songId }
            .sortedDescending()
        val removedIds = indexes.map { activeItems[it].queueItemId }.toSet()
        if (removedIds.isEmpty()) return emptyList()
        activeItems = activeItems.filter { it.queueItemId !in removedIds }
        originalItems = originalItems.filter { it.queueItemId !in removedIds }
        return indexes
    }
}
