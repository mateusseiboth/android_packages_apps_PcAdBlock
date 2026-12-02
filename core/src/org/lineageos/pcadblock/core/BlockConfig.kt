package org.lineageos.pcadblock.core

/** One block list the person added. */
data class BlockList(val url: String, val isEnabled: Boolean = true)

/** Everything the person set. */
data class BlockConfig(
    val isEnabled: Boolean = false,
    val lists: List<BlockList> = emptyList(),
    val allow: List<String> = emptyList(),
    val block: List<String> = emptyList(),
)

/**
 * The config file, one tab-separated line per item (a URL never holds a tab):
 *   `on<TAB>1`, `list<TAB>1<TAB>https://...`, `allow<TAB>example.com`, `block<TAB>ads.example.com`.
 */
object ConfigCodec {
    fun parse(text: String): BlockConfig =
        text.lineSequence().map { it.split('\t') }.fold(BlockConfig(), ::applyLine)

    private val LINE_HANDLERS: Map<String, (BlockConfig, List<String>) -> BlockConfig> = mapOf(
        "on" to { c, p -> c.copy(isEnabled = p.getOrNull(1) == "1") },
        "list" to { c, p -> p.getOrNull(2)?.let { c.copy(lists = c.lists + BlockList(it, p[1] == "1")) } ?: c },
        "allow" to { c, p -> p.getOrNull(1)?.let { c.copy(allow = c.allow + it) } ?: c },
        "block" to { c, p -> p.getOrNull(1)?.let { c.copy(block = c.block + it) } ?: c },
    )

    private fun applyLine(config: BlockConfig, parts: List<String>): BlockConfig =
        LINE_HANDLERS[parts[0]]?.invoke(config, parts) ?: config

    fun serialize(config: BlockConfig): String = buildString {
        append("on\t").append(if (config.isEnabled) "1" else "0").append('\n')
        config.lists.forEach { append("list\t").append(if (it.isEnabled) "1" else "0").append('\t').append(it.url).append('\n') }
        config.allow.forEach { append("allow\t").append(it).append('\n') }
        config.block.forEach { append("block\t").append(it).append('\n') }
    }
}
