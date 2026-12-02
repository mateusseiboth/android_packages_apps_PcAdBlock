package org.lineageos.pcadblock.core

/**
 * Reads one line of a block list. The formats it knows, tried in this order:
 *  - hosts: `0.0.0.0 ads.example.com tracker.example.com  # comment`
 *  - adblock domain rule: `||ads.example.com^`
 *  - plain: `ads.example.com`
 * Comments (`#`, `!`), section headers (`[Adblock Plus]`) and anything else give no domains.
 */
object ListParser {
    private val ADDRESS_PREFIXES = listOf("0.0.0.0", "127.0.0.1", "::1", "::", "0:0:0:0:0:0:0:1")

    private val FORMATS: List<(String) -> List<String>?> = listOf(::parseHosts, ::parseAdblock, ::parsePlain)

    fun parseLine(line: String): List<String> {
        val text = line.substringBefore('#').trim()
        if (text.isEmpty() || text.startsWith("!") || text.startsWith("[")) return emptyList()
        return FORMATS.firstNotNullOfOrNull { it(text) }.orEmpty().mapNotNull(DomainName::normalize)
    }

    private fun parseHosts(text: String): List<String>? {
        val parts = text.split(Regex("\\s+"))
        if (parts.size < 2 || parts[0] !in ADDRESS_PREFIXES) return null
        return parts.drop(1)
    }

    private fun parseAdblock(text: String): List<String>? {
        if (!text.startsWith("||") || !text.endsWith("^")) return null
        val name = text.removePrefix("||").removeSuffix("^")
        return listOf(name).takeIf { name.none { it == '/' || it == '*' || it == '^' || it == '$' } }
    }

    private fun parsePlain(text: String): List<String>? =
        listOf(text).takeIf { text.none(Char::isWhitespace) }
}
