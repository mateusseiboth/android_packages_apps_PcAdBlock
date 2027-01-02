package org.lineageos.pcadblock

import android.os.SystemProperties
import java.util.concurrent.Executors
import org.lineageos.pcadblock.core.BlockConfig
import org.lineageos.pcadblock.core.BlockStatus
import org.lineageos.pcadblock.core.ListState

/**
 * The work, one job at a time on one thread: download the lists, build the hosts file, and tell init
 * (daemon/pc-adblock.rc) to bind it over /system/etc/hosts or to let go of it: only init may mount on
 * /system files under SELinux. The network manager's host names keep the file bound with ad blocking off too;
 * with neither the system's file is back.
 */
class AdBlockEngine(private val store: AdBlockStore) {
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "pcadblock-worker") }
    private val downloader = ListDownloader()
    private val builder = HostsBuilder(store)

    @Volatile
    var isUpdating = false
        private set

    /** Downloads every enabled list, then rebuilds. */
    fun requestUpdate() = worker.execute {
        isUpdating = true
        try { update() } finally { isUpdating = false }
    }

    /** Rebuilds from the lists already downloaded (an allow or block entry, the switch, the rules or host names file). */
    fun requestRebuild() = worker.execute { rebuild(store.readConfig()) }

    private fun update() {
        val config = store.readConfig()
        if (!config.isEnabled) return rebuild(config)
        store.listsDir.mkdirs()
        val states = config.lists.filter { it.isEnabled }.associate { it.url to downloadList(it.url) }
        rebuild(config, states)
    }

    private fun downloadList(url: String): ListState =
        runCatching { ListState(downloader.download(url, store.findListFile(url)), "") }
            .getOrElse { ListState(store.readStatus().lists[url]?.domainCount ?: 0, it.message ?: "failed") }

    private fun rebuild(config: BlockConfig, fresh: Map<String, ListState> = emptyMap()) {
        val old = store.readStatus()
        val hostNames = store.readHostNames()
        val isWanted = config.isEnabled || hostNames != null
        val count = if (isWanted) builder.build(config, hostNames, config.isEnabled) else 0
        val lists = config.lists.associate { it.url to (fresh[it.url] ?: old.lists[it.url] ?: ListState(0, "")) }
        val isFresh = fresh.isNotEmpty()
        store.writeStatus(BlockStatus(if (isFresh) System.currentTimeMillis() else old.lastUpdateMillis, count, lists))
        val isBound = isWanted && store.hostsFile.exists() && store.hostsFile.length() > 0
        store.setEnabledMarker(isBound)
        SystemProperties.set(ENABLED_PROPERTY, if (isBound) "1" else "0")
        // A new value each rebuild: init binds the new file (a new inode) in place of the old one.
        SystemProperties.set(GENERATION_PROPERTY, System.currentTimeMillis().toString())
    }

    companion object {
        const val ENABLED_PROPERTY = "persist.sys.pc.adblock.enabled"
        private const val GENERATION_PROPERTY = "sys.pc.adblock.generation"
    }
}
