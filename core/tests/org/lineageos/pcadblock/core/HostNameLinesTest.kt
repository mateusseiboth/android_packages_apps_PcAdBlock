package org.lineageos.pcadblock.core

import java.io.StringWriter
import org.junit.Assert.assertEquals
import org.junit.Test

class HostNameLinesTest {
    private val hostNames = "127.0.0.1       localhost\n::1             ip6-localhost\n10.0.2.2\tnas.test\n"

    @Test
    fun findsTheNamesButNotTheStockOnes() {
        val text = hostNames + "# a comment\nfd00::2  nas.test git.lan # two\nbogus\n"
        assertEquals(setOf("nas.test", "git.lan"), HostNameLines.findNames(text))
    }

    @Test
    fun theHostNamesFileIsTheHeadOfTheHostsFile() {
        val out = StringWriter()
        HostsWriter(out).apply {
            writeHead(hostNames.trimEnd())
            writeBlocked("ads.example.com")
            finish()
        }
        assertEquals(hostNames + "0.0.0.0 ads.example.com\n", out.toString())
    }

    @Test
    fun withoutHostNamesTheHeadIsTheStockOne() {
        val out = StringWriter()
        HostsWriter(out).apply {
            writeHeader()
            finish()
        }
        assertEquals("127.0.0.1\tlocalhost\n::1\tip6-localhost\n", out.toString())
    }
}
