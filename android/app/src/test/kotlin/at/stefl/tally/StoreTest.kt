package at.stefl.tally

import at.stefl.tally.count.CountStore
import at.stefl.tally.count.CountTable
import at.stefl.tally.count.ProductNames
import at.stefl.tally.explain.Code
import at.stefl.tally.explain.Symbology
import at.stefl.tally.recent.RecentStore
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.Executor
import javax.crypto.AEADBadTagException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Turns the bytes around instead of encrypting them. */
private class MirrorVault : Vault {
    var isLocked = false

    override fun seal(data: ByteArray) =
        if (isLocked) throw IOException("locked") else data.reversedArray()

    override fun open(data: ByteArray) = seal(data)
}

class StoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val vault = MirrorVault()
    private val file by lazy { File(folder.root, "file") }
    private val day = 86_400_000L
    private val link = Code("https://example.com", Symbology.QR)
    private val jar = Code("9002490100070", Symbology.EAN_13)

    private fun privateFile() = PrivateFile(file, vault, Executor { it.run() })

    @Test
    fun aCodeReadAgainMovesToTheTop() {
        val store = RecentStore(privateFile())
        store.note(link, isPrivate = false, keeps = true, time = 1)
        store.note(jar, isPrivate = false, keeps = true, time = 2)
        store.note(link, isPrivate = false, keeps = true, time = 3)
        assertEquals(listOf(link, jar), store.entries.map { it.code })
        assertEquals(store.entries, RecentStore(privateFile()).entries)
        assertFalse(file.readText().contains("example"))
    }

    @Test
    fun privateCodesAreKeptOnlyWhenPinned() {
        val store = RecentStore(privateFile())
        store.note(link, isPrivate = true, keeps = true)
        store.note(jar, isPrivate = false, keeps = false)
        assertTrue(store.entries.isEmpty())
        store.pin(link)
        store.note(link, isPrivate = true, keeps = false, time = 7)
        assertTrue(store.entry(link)!!.isPinned)
        store.unpin(link, isPrivate = true, keeps = true)
        assertNull(store.entry(link))
        assertFalse(file.exists())
    }

    @Test
    fun oldEntriesGoButPinnedOnesStay() {
        val store = RecentStore(privateFile())
        store.note(link, isPrivate = false, keeps = true, time = 0)
        store.pin(link)
        store.note(jar, isPrivate = false, keeps = true, time = 1)
        store.deleteOld(7, now = 7 * day + 1)
        assertEquals(2, store.entries.size)
        store.deleteOld(7, now = 7 * day + 2)
        assertEquals(listOf(link), store.entries.map { it.code })
    }

    @Test
    fun aLockedFileIsNotOverwritten() {
        RecentStore(privateFile()).note(link, isPrivate = false, keeps = true, time = 1)
        vault.isLocked = true
        val store = RecentStore(privateFile())
        store.note(jar, isPrivate = false, keeps = true, time = 2)
        vault.isLocked = false
        assertEquals(listOf(link), RecentStore(privateFile()).entries.map { it.code })
        store.load()
        assertEquals(listOf(jar, link), store.entries.map { it.code })
    }

    @Test
    fun anUnreadableFileIsEmpty() {
        file.writeText("nonsense")
        assertTrue(RecentStore(privateFile()).entries.isEmpty())
        assertEquals(0, CountStore(privateFile()).total)
        assertTrue(ProductNames(privateFile()).names.isEmpty())
        val broken =
            object : Vault {
                override fun seal(data: ByteArray) = data

                override fun open(data: ByteArray) = throw AEADBadTagException()
            }
        assertNull(PrivateFile(file, broken).read())
    }

    @Test
    fun aPackWithASerialNumberCountsOnce() {
        val store = CountStore(privateFile())
        val pack = Code("0109002490100070" + "21A1", Symbology.DATA_MATRIX)
        val other = Code("0109002490100070" + "21A2", Symbology.DATA_MATRIX)
        assertTrue(store.add(pack))
        assertFalse(store.add(pack))
        assertTrue(store.add(other))
        // The bars of the same product are on the same line.
        assertTrue(store.add(jar))
        assertEquals(1, store.lines.size)
        assertEquals(3, store.total)
        assertFalse(store.add(Code("WIFI:S:Home;P:secret12;;", Symbology.QR)))

        val again = CountStore(privateFile())
        assertEquals(store.lines, again.lines)
        assertFalse(again.add(pack))
        again.set(again.lines.first().key, 0)
        assertTrue(again.add(pack))
    }

    @Test
    fun aNameIsShortAndCanBeTakenAway() {
        val names = ProductNames(privateFile())
        names.set("  " + "x".repeat(99) + " ", "1")
        assertEquals("x".repeat(60), ProductNames(privateFile()).names["1"])
        names.set(" ", "1")
        assertFalse(file.exists())
    }

    @Test
    fun theTableIsSafeForSpreadsheets() {
        val rows = listOf(listOf("Name", "Number"), listOf("=1+1;\"a\"", "2"))
        val start = "\uFEFF"
        assertEquals(
            start + "Name,Number\r\n\"'=1+1;\"\"a\"\"\",2\r\n",
            CountTable.text(rows, Locale.US),
        )
        assertTrue(CountTable.text(rows, Locale.GERMANY).startsWith(start + "Name;Number\r\n"))
    }
}
