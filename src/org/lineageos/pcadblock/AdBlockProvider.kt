package org.lineageos.pcadblock

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import org.lineageos.pcadblock.core.BlockConfig
import org.lineageos.pcadblock.core.BlockList
import org.lineageos.pcadblock.core.DomainName

/**
 * Settings' view of ad blocking, for Settings of every user (the system app; anyone else gets nothing). Every method answers with the
 * state, so the page redraws from one call.
 *   get_state | set_enabled(enabled) | add_list(value) | remove_list(value) | set_list_enabled(value, enabled)
 *   update_now | add_allow(value) | remove_allow(value) | add_block(value) | remove_block(value)
 * The state: enabled, updating, last_update, blocked_count, list_urls[], list_enabled[], list_counts[],
 * list_errors[], allow[], block[].
 */
class AdBlockProvider : ContentProvider() {
    private val app get() = context!!.applicationContext as AdBlockApp

    private val changes: Map<String, (BlockConfig, String, Boolean) -> BlockConfig> = mapOf(
        METHOD_SET_ENABLED to { c, _, on -> c.copy(isEnabled = on) },
        METHOD_ADD_LIST to { c, v, _ -> addList(c, v) },
        METHOD_REMOVE_LIST to { c, v, _ -> c.copy(lists = c.lists.filterNot { it.url == v }) },
        METHOD_SET_LIST_ENABLED to { c, v, on -> c.copy(lists = c.lists.map { if (it.url == v) it.copy(isEnabled = on) else it }) },
        METHOD_ADD_ALLOW to { c, v, _ -> addName(c.allow, v)?.let { c.copy(allow = it) } ?: c },
        METHOD_REMOVE_ALLOW to { c, v, _ -> c.copy(allow = c.allow - v) },
        METHOD_ADD_BLOCK to { c, v, _ -> addName(c.block, v)?.let { c.copy(block = it) } ?: c },
        METHOD_REMOVE_BLOCK to { c, v, _ -> c.copy(block = c.block - v) },
    )

    // After a change, what has to run: a download (a new or re-enabled list, Update now) or a rebuild.
    private val downloads = setOf(METHOD_ADD_LIST, METHOD_SET_LIST_ENABLED, METHOD_SET_ENABLED)

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        // Settings of any user (user 10 calls as uid 1010000): the system app's app id, not its uid.
        if (UserHandle.getAppId(Binder.getCallingUid()) != Process.SYSTEM_UID) return null
        val value = extras?.getString(KEY_VALUE).orEmpty()
        val on = extras?.getBoolean(KEY_ENABLED) ?: false
        changes[method]?.let { change ->
            app.store.updateConfig { change(it, value, on) }
            if (method in downloads) app.engine.requestUpdate() else app.engine.requestRebuild()
        }
        if (method == METHOD_UPDATE_NOW) app.engine.requestUpdate()
        return buildState()
    }

    private fun addList(config: BlockConfig, url: String): BlockConfig {
        val clean = url.trim()
        val isWeb = clean.startsWith("https://") || clean.startsWith("http://")
        return if (!isWeb || config.lists.any { it.url == clean }) config else config.copy(lists = config.lists + BlockList(clean))
    }

    private fun addName(names: List<String>, raw: String): List<String>? {
        val name = DomainName.normalize(raw) ?: return null
        return if (name in names) null else names + name
    }

    private fun buildState(): Bundle {
        val config = app.store.readConfig()
        val status = app.store.readStatus()
        val states = config.lists.map { status.lists[it.url] }
        return Bundle().apply {
            putBoolean(KEY_ENABLED, config.isEnabled)
            putBoolean("updating", app.engine.isUpdating)
            putLong("last_update", status.lastUpdateMillis)
            putInt("blocked_count", status.blockedCount)
            putStringArray("list_urls", config.lists.map { it.url }.toTypedArray())
            putBooleanArray("list_enabled", config.lists.map { it.isEnabled }.toBooleanArray())
            putIntArray("list_counts", states.map { it?.domainCount ?: 0 }.toIntArray())
            putStringArray("list_errors", states.map { it?.error.orEmpty() }.toTypedArray())
            putStringArray("allow", config.allow.toTypedArray())
            putStringArray("block", config.block.toTypedArray())
        }
    }

    override fun onCreate() = true
    override fun query(uri: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0

    companion object {
        const val METHOD_GET_STATE = "get_state"
        const val METHOD_SET_ENABLED = "set_enabled"
        const val METHOD_ADD_LIST = "add_list"
        const val METHOD_REMOVE_LIST = "remove_list"
        const val METHOD_SET_LIST_ENABLED = "set_list_enabled"
        const val METHOD_UPDATE_NOW = "update_now"
        const val METHOD_ADD_ALLOW = "add_allow"
        const val METHOD_REMOVE_ALLOW = "remove_allow"
        const val METHOD_ADD_BLOCK = "add_block"
        const val METHOD_REMOVE_BLOCK = "remove_block"
        const val KEY_VALUE = "value"
        const val KEY_ENABLED = "enabled"
    }
}
