package org.lineageos.pcadblock

import android.content.Context
import java.io.File
import java.security.MessageDigest
import org.lineageos.pcadblock.core.BlockConfig
import org.lineageos.pcadblock.core.BlockStatus
import org.lineageos.pcadblock.core.ConfigCodec
import org.lineageos.pcadblock.core.StatusCodec

/**
 * Where everything lives. The system reads `hosts` and `enabled` from SHARED_DIR (pc-adblock-apply binds
 * the file over /system/etc/hosts), and the network manager writes `app-rules.json` and `host-names` there; the config, the status and each list's names stay in the app's own files.
 */
class AdBlockStore(context: Context, val sharedDir: File = File(SHARED_DIR)) {
    private val home = context.filesDir
    private val configFile = File(home, "config")
    private val statusFile = File(home, "status")
    val listsDir = File(home, "lists")

    val hostsFile get() = File(sharedDir, "hosts")
    val enabledFile get() = File(sharedDir, "enabled")
    val appRulesFile get() = File(sharedDir, "app-rules.json")

    /** The network manager's host names (a hosts file), absent when it has none. */
    val hostNamesFile get() = File(sharedDir, HOST_NAMES)

    @Synchronized
    fun readConfig(): BlockConfig = runCatching { ConfigCodec.parse(configFile.readText()) }.getOrDefault(BlockConfig())

    @Synchronized
    fun updateConfig(change: (BlockConfig) -> BlockConfig): BlockConfig =
        change(readConfig()).also { configFile.writeText(ConfigCodec.serialize(it)) }

    fun readStatus(): BlockStatus = runCatching { StatusCodec.parse(statusFile.readText()) }.getOrDefault(BlockStatus())

    fun writeStatus(status: BlockStatus) = statusFile.writeText(StatusCodec.serialize(status))

    fun findListFile(url: String): File = File(listsDir, hashOf(url) + ".txt")

    fun readAppRules(): String = runCatching { appRulesFile.readText() }.getOrDefault("")

    fun readHostNames(): String? = runCatching { hostNamesFile.readText() }.getOrNull()?.takeIf { it.isNotBlank() }

    fun setEnabledMarker(isEnabled: Boolean) {
        if (isEnabled) enabledFile.writeText("1\n") else enabledFile.delete()
        enabledFile.setReadable(true, false)
    }

    private fun hashOf(url: String): String =
        MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).take(8).joinToString("") { "%02x".format(it) }

    companion object {
        const val SHARED_DIR = "/data/misc/pc-dnsfilter"
        const val HOST_NAMES = "host-names"
    }
}
