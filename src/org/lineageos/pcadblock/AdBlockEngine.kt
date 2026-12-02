package org.lineageos.pcadblock

import android.os.SystemProperties
import java.util.concurrent.Executors
import org.lineageos.pcadblock.core.BlockConfig
import org.lineageos.pcadblock.core.BlockStatus
import org.lineageos.pcadblock.core.ListState

/**
 * The work, one job at a time on one thread: download the lists, build the hosts file, tell
 * pc-adblock-apply (a root init service) to bind it over /system/etc/hosts or to let go of it.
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

    /** Rebuilds from the lists already downloaded (an allow or block entry, the switch, the rules file). */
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
        val count = if (config.isEnabled) builder.build(config) else 0
        val lists = config.lists.associate { it.url to (fresh[it.url] ?: old.lists[it.url] ?: ListState(0, "")) }
        val isFresh = fresh.isNotEmpty()
        store.writeStatus(BlockStatus(if (isFresh) System.currentTimeMillis() else old.lastUpdateMillis, count, lists))
        store.setEnabledMarker(config.isEnabled && store.hostsFile.exists())
        SystemProperties.set("ctl.start", APPLY_SERVICE)
    }

    companion object {
        private const val APPLY_SERVICE = "pc_adblock_apply"
    }
}
