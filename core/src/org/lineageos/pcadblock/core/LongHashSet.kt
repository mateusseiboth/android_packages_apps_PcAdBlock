package org.lineageos.pcadblock.core

/**
 * A set of domain names kept as 64-bit hashes (8 bytes each, not the strings), so a million names take
 * about 16 MB. Two different names with the same 64-bit hash would make one of them be skipped: odds are
 * about 1 in 10^7 for a million names, and the cost is one domain left unblocked.
 */
class LongHashSet(initialCapacity: Int = 1 shl 16) {
    private var table = LongArray(roundUp(initialCapacity))
    var size = 0
        private set

    /** Adds the name; false when it was already there. */
    fun add(name: String): Boolean = insert(table, hash(name)).also { isNew -> if (isNew) grow() }

    private fun grow() {
        size++
        if (size * 2 <= table.size) return
        val bigger = LongArray(table.size * 2)
        for (key in table) if (key != 0L) insert(bigger, key)
        table = bigger
    }

    private fun insert(into: LongArray, key: Long): Boolean {
        val mask = into.size - 1
        var slot = (key xor (key ushr 32)).toInt() and mask
        while (into[slot] != 0L) {
            if (into[slot] == key) return false
            slot = (slot + 1) and mask
        }
        into[slot] = key
        return true
    }

    private fun hash(name: String): Long {
        var h = -3750763034362895579L // FNV-1a offset basis
        name.forEach { h = (h xor it.code.toLong()) * 1099511628211L }
        h = h xor (h ushr 29)
        return if (h == 0L) 1L else h
    }

    private fun roundUp(n: Int): Int = generateSequence(16) { it * 2 }.first { it >= n }
}
