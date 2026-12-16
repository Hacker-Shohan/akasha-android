package app.akasha

import app.akasha.data.Entry
import app.akasha.data.Merger
import app.akasha.data.MoneyFmt
import app.akasha.data.TimeUtil
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class CoreTest {

    private fun entry(
        id: String = "11111111-1111-1111-1111-111111111111",
        updatedAt: String = "2026-12-15T10:00:00.000000Z",
        text: String = "x",
        deleted: Boolean = false,
    ) = Entry(
        id = id, type = "note", amount = null, currency = "USD", text = text,
        tagsJson = "[\"memory\"]", pinned = true, source = "app",
        createdAt = "2026-12-15T09:00:00.000000Z", updatedAt = updatedAt,
        deleted = deleted,
    )

    @Test
    fun jsonRoundTrip() {
        val e = Entry(
            id = "22222222-2222-2222-2222-222222222222", type = "spend",
            amount = 450.5, currency = "USD", text = "rickshaw #transport",
            tagsJson = "[\"transport\"]", pinned = false, source = "app",
            createdAt = "2026-12-15T10:00:00.000000Z",
            updatedAt = "2026-12-15T10:00:00.000000Z", deleted = false,
        )
        val back = Entry.fromJson(JSONObject(e.toJson().toString()))
        assertEquals(e, back)
        assertEquals(listOf("transport"), back.tags)
    }

    @Test
    fun jsonNoteAmountNull() {
        val o = JSONObject(
            """{"id":"33333333-3333-3333-3333-333333333333","type":"note","amount":null,
               "currency":"USD","text":"hi","tags":["journal"],"pinned":false,
               "source":"web","created_at":"2026-12-15T06:00:00Z",
               "updated_at":"2026-12-15T06:00:00.000000Z","deleted":false}"""
        )
        val e = Entry.fromJson(o)
        assertNull(e.amount)
        assertTrue(e.isJournal)
        assertEquals("2026-12-15", e.journalDate)
    }

    @Test
    fun mergeNewerWins() {
        val old = entry(updatedAt = "2026-12-15T10:00:00.000000Z", text = "old")
        val new = entry(updatedAt = "2026-12-15T11:00:00.000000Z", text = "new")
        assertEquals("new", Merger.winner(old, new)?.text)
        assertNull(Merger.winner(new, old))
        // tie keeps existing local copy
        assertNull(Merger.winner(old, old.copy(text = "tie")))
    }

    @Test
    fun mergeEntriesKeepsLocalOnlyAndTombstones() {
        val localOnly = entry(id = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", text = "mine")
        val merged = Merger.mergeEntries(listOf(localOnly), emptyList())
        assertEquals(1, merged.size)
        assertEquals("mine", merged[0].text)
        val tombstone = entry(
            id = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", text = "mine",
            updatedAt = "2026-12-15T12:00:00.000000Z", deleted = true,
        )
        val after = Merger.mergeEntries(merged, listOf(tombstone))
        assertTrue(after[0].deleted)
    }

    @Test
    fun timeFormatAndParse() {
        val iso = TimeUtil.nowIso()
        assertTrue(iso.matches(Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{6}Z""")))
        assertTrue(TimeUtil.parse(iso) != null)
        // journal stamp without fractional seconds
        assertTrue(TimeUtil.parse("2026-12-15T06:00:00Z") != null)
        // Dhaka is UTC+6: 20:00Z is next day locally
        val d = TimeUtil.localDate("2026-12-15T20:00:00.000000Z", ZoneId.of("Asia/Dhaka"))
        assertEquals("2026-12-16", d.toString())
    }

    @Test
    fun bumpAfterIsStrictlyGreater() {
        val prev = "2999-01-01T00:00:00.000000Z" // future: now < prev
        assertTrue(TimeUtil.bumpAfter(prev) > prev)
    }

    @Test
    fun moneyFormat() {
        assertEquals("450", MoneyFmt.amount(450.0))
        assertEquals("1,234.50", MoneyFmt.amount(1234.5))
        assertEquals("15,000", MoneyFmt.amount(15000.0))
        assertEquals("−$450", MoneyFmt.signed("$", "spend", 450.0))
        assertEquals("+$15,000", MoneyFmt.signed("$", "earn", 15000.0))
        assertEquals("$0", MoneyFmt.net("$", 0.0))
        assertEquals("−$1,200", MoneyFmt.net("$", -1200.0))
    }
}
