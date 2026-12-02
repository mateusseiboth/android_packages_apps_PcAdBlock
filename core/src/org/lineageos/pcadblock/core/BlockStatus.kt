package org.lineageos.pcadblock.core

/** What the last update did to one list: how many names it gave, or why it failed. */
data class ListState(val domainCount: Int, val error: String)

/** What the page shows: when the lists were last built, how many names are blocked, and each list's state. */
data class BlockStatus(
    val lastUpdateMillis: Long = 0L,
    val blockedCount: Int = 0,
    val lists: Map<String, ListState> = emptyMap(),
)

/** `status<TAB>millis<TAB>count`, `list<TAB>url<TAB>count<TAB>error`. */
object StatusCodec {
    fun parse(text: String): BlockStatus =
        text.lineSequence().map { it.split('\t') }.fold(BlockStatus(), ::applyLine)

    private fun applyLine(status: BlockStatus, parts: List<String>): BlockStatus = when (parts[0]) {
        "status" -> status.copy(
            lastUpdateMillis = parts.getOrNull(1)?.toLongOrNull() ?: 0L,
            blockedCount = parts.getOrNull(2)?.toIntOrNull() ?: 0,
        )
        "list" -> status.copy(lists = status.lists + (parts.getOrElse(1) { "" } to ListState(
            parts.getOrNull(2)?.toIntOrNull() ?: 0, parts.getOrElse(3) { "" })))
        else -> status
    }

    fun serialize(status: BlockStatus): String = buildString {
        append("status\t${status.lastUpdateMillis}\t${status.blockedCount}\n")
        status.lists.forEach { (url, state) -> append("list\t$url\t${state.domainCount}\t${state.error}\n") }
    }
}
