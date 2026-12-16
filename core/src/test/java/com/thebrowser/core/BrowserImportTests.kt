package com.thebrowser.core

import com.thebrowser.core.util.BrowserImport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BrowserImportTests {
    private fun parse(name: String, text: String) = BrowserImport.parse(name, text.toByteArray(), "p")

    @Test fun netscapeHtmlBookmarksAreRead() {
        val html = """<!DOCTYPE NETSCAPE-Bookmark-file-1><DL><p><DT><H3>News</H3><DL><p><DT><A HREF="https://example.com/a">A</A></DL><p></DL><p>"""
        val r = parse("Bookmarks.html", html)
        assertEquals(1, r.bookmarks.size)
        assertEquals("News", r.bookmarks[0].folder)
    }

    @Test fun chromiumBookmarksJsonKeepsFolders() {
        val j = """{"roots":{"bookmark_bar":{"name":"Bookmarks bar","type":"folder","children":[
            {"type":"url","name":"Top","url":"https://top.example"},
            {"type":"folder","name":"Work","children":[{"type":"url","name":"Docs","url":"https://docs.example"}]}]}}}"""
        val r = parse("Bookmarks", j)
        assertEquals(2, r.bookmarks.size)
        assertEquals("", r.bookmarks.first { it.title == "Top" }.folder)
        assertEquals("Work", r.bookmarks.first { it.title == "Docs" }.folder)
        assertTrue(r.history.isEmpty())
    }

    @Test fun takeoutHistoryIsHistoryNotBookmarks() {
        val j = """{"Browser History":[{"title":"Hi","url":"https://h.example","time_usec":1700000000000000}]}"""
        val r = parse("BrowserHistory.json", j)
        assertTrue(r.bookmarks.isEmpty())
        assertEquals(1, r.history.size)
        assertEquals(1_700_000_000_000L, r.history[0].time)
    }

    @Test fun arcSavedTabsBecomeBookmarks() {
        val j = """{"sidebar":{"items":[{"data":{"tab":{"savedURL":"https://arc.example/x","savedTitle":"X"}}}]}}"""
        val r = parse("StorableSidebar.json", j)
        assertEquals(1, r.bookmarks.size)
        assertEquals("X", r.bookmarks[0].title)
    }

    @Test fun timeUnitsAreConverted() {
        assertEquals(1_700_000_000_000L, BrowserImport.toEpochMillis(1_700_000_000.0))          // seconds
        assertEquals(1_700_000_000_000L, BrowserImport.toEpochMillis(1_700_000_000_000.0))      // milliseconds
        assertEquals(1_700_000_000_000L, BrowserImport.toEpochMillis(1_700_000_000_000_000.0))  // microseconds
        assertEquals(1_700_000_000_000L, BrowserImport.toEpochMillis((1_700_000_000_000L + 11_644_473_600_000L) * 1000.0)) // WebKit epoch
    }

    @Test fun passwordCsvFromDifferentBrowsersIsRead() {
        val chrome = "name,url,username,password,note\nEx,https://ex.com/login,me,pw1,\n"
        val safari = "Title,URL,Username,Password,Notes,OTPAuth\nEx,https://s.com,you,pw2,n,\n"
        val bitwarden = "folder,favorite,type,name,notes,fields,reprompt,login_uri,login_username,login_password,login_totp\n,,login,B,,,,bw.com,u,pw3,\n"
        assertEquals("https://ex.com", parse("p.csv", chrome).passwords.single().origin)
        assertEquals("pw2", parse("p.csv", safari).passwords.single().password)
        val b = parse("p.csv", bitwarden).passwords.single()
        assertEquals("https://bw.com", b.origin); assertEquals("pw3", b.password)
    }

    @Test fun zipFilesAreReadByContent() {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            z.putNextEntry(ZipEntry("Safari/History.json")); z.write("""{"history":[{"destination_url":"https://z.example","title":"Z","time_usec":1700000000000000}]}""".toByteArray()); z.closeEntry()
            z.putNextEntry(ZipEntry("Safari/Bookmarks.html")); z.write("""<DL><DT><A HREF="https://b.example">B</A></DL>""".toByteArray()); z.closeEntry()
            z.putNextEntry(ZipEntry("Safari/photo.png")); z.write(ByteArray(10)); z.closeEntry()
        }
        val r = BrowserImport.parse("export.zip", bos.toByteArray(), "p")
        assertEquals(1, r.history.size)
        assertEquals(1, r.bookmarks.size)
    }

    @Test fun unknownFilesAreReportedNotGuessed() {
        val r = parse("notes.txt", "hello world")
        assertTrue(r.isEmpty)
        assertTrue(r.notes.isNotEmpty())
    }
}

class CssColorTests {
    @Test fun hexAndRgbAreParsed() {
        assertEquals(0xFF112233.toInt(), com.thebrowser.core.util.CssColor.parse("#112233"))
        assertEquals(0xFFAABBCC.toInt(), com.thebrowser.core.util.CssColor.parse("#abc"))
        assertEquals(0xFF0A141E.toInt(), com.thebrowser.core.util.CssColor.parse("rgb(10, 20, 30)"))
        assertEquals(0xFF0A141E.toInt(), com.thebrowser.core.util.CssColor.parse("rgba(10,20,30,0.9)"))
    }
    @Test fun transparentAndJunkAreNull() {
        assertEquals(null, com.thebrowser.core.util.CssColor.parse("rgba(0, 0, 0, 0)"))
        assertEquals(null, com.thebrowser.core.util.CssColor.parse("transparent"))
        assertEquals(null, com.thebrowser.core.util.CssColor.parse("banana"))
    }
    @Test fun lightnessPicksReadableText() {
        assertTrue(com.thebrowser.core.util.CssColor.isLight(0xFFFFFFFF.toInt()))
        assertTrue(!com.thebrowser.core.util.CssColor.isLight(0xFF101010.toInt()))
    }
}
