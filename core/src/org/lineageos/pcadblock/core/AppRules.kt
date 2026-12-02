package org.lineageos.pcadblock.core

/**
 * The per-app rules file the network manager writes, /data/misc/pc-dnsfilter/app-rules.json:
 * `{"version":1,"rules":[{"uid":10123,"domain":"example.com","action":"block"}]}`, uid -1 meaning every app.
 * A hosts file has no notion of the asking app, so only the rules for every app (uid -1) take effect here.
 */
object AppRules {
    const val EVERY_APP = -1

    private val OBJECT = Regex("\\{[^{}]*\\}")
    private val UID = Regex("\"uid\"\\s*:\\s*(-?\\d+)")
    private val DOMAIN = Regex("\"domain\"\\s*:\\s*\"([^\"]*)\"")
    private val ACTION = Regex("\"action\"\\s*:\\s*\"([^\"]*)\"")

    data class Rule(val uid: Int, val domain: String, val action: String)

    fun parse(json: String): List<Rule> = OBJECT.findAll(json).mapNotNull { toRule(it.value) }.toList()

    /** Domains to block for every app. */
    fun findGlobalBlocks(json: String): List<String> = findGlobal(json, "block")

    /** Domains to let through for every app. */
    fun findGlobalAllows(json: String): List<String> = findGlobal(json, "allow")

    private fun findGlobal(json: String, action: String) =
        parse(json).filter { it.uid == EVERY_APP && it.action == action }.map { it.domain }

    private fun toRule(text: String): Rule? {
        val uid = UID.find(text)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        val domain = DOMAIN.find(text)?.groupValues?.get(1) ?: return null
        val action = ACTION.find(text)?.groupValues?.get(1) ?: return null
        return Rule(uid, domain, action)
    }
}
