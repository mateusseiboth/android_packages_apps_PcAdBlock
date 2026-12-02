package org.lineageos.pcadblock.core

/** Domain names as the lists write them: lowercase, no trailing dot, valid labels, never an address. */
object DomainName {
    private const val MAX_LENGTH = 253
    private const val MAX_LABEL = 63
    private val LABEL = Regex("[a-z0-9_]([a-z0-9_-]*[a-z0-9_])?")

    // Names the system's own hosts file has or that never mean a site.
    private val RESERVED = setOf(
        "localhost", "localhost.localdomain", "local", "broadcasthost", "ip6-localhost", "ip6-loopback",
        "ip6-localnet", "ip6-mcastprefix", "ip6-allnodes", "ip6-allrouters", "ip6-allhosts", "0.0.0.0",
    )

    /** The normalized name, or null when the text is not a blockable domain. */
    fun normalize(raw: String): String? {
        val name = raw.trim().trimEnd('.').lowercase()
        if (name.isEmpty() || name.length > MAX_LENGTH || name in RESERVED) return null
        val labels = name.split('.')
        if (labels.size < 2 || !labels.all(::isLabel)) return null
        return name.takeUnless { isAddress(labels) }
    }

    private fun isLabel(label: String) = label.length <= MAX_LABEL && LABEL.matches(label)

    private fun isAddress(labels: List<String>) = labels.all { it.all(Char::isDigit) }

    /** The name and every parent of it: `a.b.example.com`, `b.example.com`, `example.com`. */
    fun listSuffixes(name: String): Sequence<String> =
        generateSequence(name) { it.substringAfter('.', "").takeIf { rest -> rest.contains('.') } }
}
