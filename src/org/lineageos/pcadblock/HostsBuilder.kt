package org.lineageos.pcadblock

import java.io.File
import org.lineageos.pcadblock.core.AllowRules
import org.lineageos.pcadblock.core.AppRules
import org.lineageos.pcadblock.core.BlockConfig
import org.lineageos.pcadblock.core.DomainName
import org.lineageos.pcadblock.core.HostNameLines
import org.lineageos.pcadblock.core.HostsWriter
import org.lineageos.pcadblock.core.LongHashSet

/**
 * Merges the network manager's host names (on top, in place of the stock header), the enabled lists' names, the
 * person's own blocks and the per-app rules for every app into one hosts file, minus the allowed names and the
 * host names. One pass over each file, one name at a time; the only thing kept in memory is the set of hashes that
 * removes duplicates. With ad blocking off ([isBlocking] false) the file is only the host names.
 */
class HostsBuilder(private val store: AdBlockStore) {
    /** Writes the file and returns how many names it blocks. */
    fun build(config: BlockConfig, hostNames: String?, isBlocking: Boolean): Int {
        val rules = store.readAppRules()
        val hostNameSet = hostNames?.let(HostNameLines::findNames).orEmpty()
        val allow = AllowRules(config.allow + AppRules.findGlobalAllows(rules) + hostNameSet)
        val seen = LongHashSet()
        val temp = File(store.sharedDir, "hosts.tmp")
        temp.bufferedWriter().use { out ->
            val writer = HostsWriter(out)
            hostNames?.let(writer::writeHead) ?: writer.writeHeader()
            fun offer(raw: String) {
                val name = DomainName.normalize(raw) ?: return
                if (!allow.isAllowed(name) && seen.add(name)) writer.writeBlocked(name)
            }
            val blocks = (config.block + AppRules.findGlobalBlocks(rules)).takeIf { isBlocking }.orEmpty()
            val lists = config.lists.filter { isBlocking && it.isEnabled }
            blocks.forEach(::offer)
            lists.map { store.findListFile(it.url) }
                .filter { it.exists() }.forEach { it.forEachLine(Charsets.UTF_8, ::offer) }
            writer.finish()
        }
        temp.setReadable(true, false)
        temp.renameTo(store.hostsFile)
        return seen.size
    }
}
