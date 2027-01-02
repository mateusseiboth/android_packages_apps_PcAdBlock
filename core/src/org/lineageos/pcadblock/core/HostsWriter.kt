package org.lineageos.pcadblock.core

import java.io.Writer

/**
 * Writes the hosts file the system reads: the two names Android ships (or the network manager's host names file,
 * which starts with them), then the blocked names, many per
 * line. bionic's reader scans the whole file on every lookup, and a line holds up to 8 KB, so lines of up to
 * about 900 bytes keep both the number of lines and the work per lookup small.
 */
class HostsWriter(private val out: Writer) {
    private val line = StringBuilder()

    fun writeHeader() {
        out.write("127.0.0.1\tlocalhost\n::1\tip6-localhost\n")
    }

    /** The network manager's host names file in place of the header: it already starts with the two stock names. */
    fun writeHead(hostNames: String) {
        out.write(hostNames.trimEnd('\n') + "\n")
    }

    fun writeBlocked(domain: String) {
        if (line.isEmpty()) line.append(BLOCK_ADDRESS)
        line.append(' ').append(domain)
        if (line.length >= MAX_LINE) flushLine()
    }

    fun finish() {
        flushLine()
        out.flush()
    }

    private fun flushLine() {
        if (line.isEmpty()) return
        out.write(line.append('\n').toString())
        line.setLength(0)
    }

    companion object {
        const val BLOCK_ADDRESS = "0.0.0.0"
        private const val MAX_LINE = 900
    }
}
