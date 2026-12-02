package org.lineageos.pcadblock

import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import org.lineageos.pcadblock.core.ListParser

/**
 * Downloads one list and keeps only its names, one per line, in a file of ours. It reads the answer line by
 * line and never holds the list in memory, so a list of hundreds of thousands of lines costs a few KB.
 */
class ListDownloader {
    /** The number of names written, or an IOException with a short reason. */
    fun download(url: String, target: File): Int {
        val connection = open(url)
        val temp = File(target.parentFile, target.name + ".tmp")
        try {
            val count = connection.inputStream.use { copyNames(it, temp) }
            if (!temp.renameTo(target)) throw IOException("cannot save")
            return count
        } finally {
            connection.disconnect()
            temp.delete()
        }
    }

    private fun copyNames(stream: java.io.InputStream, temp: File): Int {
        var count = 0
        var bytes = 0L
        temp.bufferedWriter().use { out ->
            BufferedReader(InputStreamReader(LimitedInput(stream) { bytes = it; bytes > MAX_BYTES })).forEachLine { line ->
                ListParser.parseLine(line).forEach {
                    out.write(it)
                    out.write("\n")
                    count++
                }
            }
        }
        return count
    }

    private fun open(url: String): HttpURLConnection {
        val parsed = URL(url)
        if (parsed.protocol != "https" && parsed.protocol != "http") throw IOException("not a web address")
        val connection = parsed.openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.instanceFollowRedirects = true
        if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("server answered ${connection.responseCode}")
        return connection
    }

    /** Stops a list that is bigger than MAX_BYTES instead of filling the disk. */
    private class LimitedInput(private val inner: java.io.InputStream, private val isOver: (Long) -> Boolean) :
        java.io.InputStream() {
        private var total = 0L

        override fun read(): Int = inner.read().also { if (it >= 0) count(1) }

        override fun read(b: ByteArray, off: Int, len: Int): Int = inner.read(b, off, len).also { if (it > 0) count(it) }

        private fun count(n: Int) {
            total += n
            if (isOver(total)) throw IOException("list too big")
        }

        override fun close() = inner.close()
    }

    companion object {
        private const val TIMEOUT_MS = 20_000
        private const val MAX_BYTES = 128L * 1024 * 1024
    }
}
