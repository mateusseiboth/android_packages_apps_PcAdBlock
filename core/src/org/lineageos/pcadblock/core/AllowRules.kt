package org.lineageos.pcadblock.core

/** The person's exceptions: allowing `example.com` also allows every name under it. */
class AllowRules(allowed: Collection<String>) {
    private val names: Set<String> = allowed.mapNotNull(DomainName::normalize).toSet()

    fun isAllowed(domain: String): Boolean = names.isNotEmpty() && DomainName.listSuffixes(domain).any { it in names }
}
