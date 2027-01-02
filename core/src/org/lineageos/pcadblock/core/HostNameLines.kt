package org.lineageos.pcadblock.core

/**
 * The network manager's host names file (/data/misc/pc-dnsfilter/host-names): a hosts file, the two stock lines and
 * then `address<TAB>name` per entry the person added. Its names are allowed, so no block list shadows them.
 */
object HostNameLines {
    private val STOCK = setOf("localhost", "ip6-localhost")
    private val SPACES = Regex("\\s+")

    fun findNames(text: String): Set<String> =
        text.lineSequence()
            .map { it.substringBefore('#').trim().split(SPACES) }
            .filter { it.size >= 2 }
            .flatMap { it.drop(1) }
            .map { it.trimEnd('.').lowercase() }
            .filter { it !in STOCK }
            .toSet()
}
