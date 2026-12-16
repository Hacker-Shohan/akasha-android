package app.akasha

import app.akasha.data.Entry
import app.akasha.data.Journal
import app.akasha.data.Merger
import app.akasha.data.Transfer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class TransferTest {

    private fun entry(
        id: String,
        type: String = "note",
        text: String = "x",
        updatedAt: String = "2026-12-15T10:00:00.000000Z",
        deleted: Boolean = false,
    ) = Entry(
        id = id, type = type, amount = if (type == "note") null else 100.0,
        currency = "USD", text = text, tagsJson = "[]", pinned = false,
        source = "app", createdAt = "2026-12-15T09:00:00.000000Z",
        updatedAt = updatedAt, deleted = deleted,
    )

    @Test
    fun exportImportRoundTrip() {
        val entries = listOf(
            entry("11111111-1111-1111-1111-111111111111", "spend", "rickshaw"),
            entry("22222222-2222-2222-2222-222222222222", "note", "idea"),
            entry("33333333-3333-3333-3333-333333333333", "note", "gone", deleted = true),
        )
        val journals = listOf(
            Journal(
                date = "2026-12-15", entryId = "44444444-4444-4444-4444-444444444444",
                title = "Day one", text = "hello journal",
                createdAt = "2026-12-15T10:00:00.000000Z",
                updatedAt = "2026-12-15T11:00:00.000000Z", deleted = false,
            )
        )
        val json = Transfer.buildExport(entries, journals, "BDT", "৳", "2026-12-15T12:00:00.000000Z")
        val parsed = Transfer.parse(json)
        assertEquals(entries.sortedBy { it.id }, parsed.entries.sortedBy { it.id })
        assertEquals(journals, parsed.journals)
        assertEquals("BDT", parsed.currencyCode)
        assertEquals("৳", parsed.currencySymbol)
    }

    @Test
    fun importWebExportFormat() {
        // Shape of web Akasha GET /api/export: journals carry delta/html/
        // share fields, no currency, no journal deleted flag.
        val web = """
        {"app":"akasha","exported_at":"2026-12-15T12:00:00.000000Z",
         "entries":[
           {"id":"AAAAAAAA-AAAA-AAAA-AAAA-AAAAAAAAAAAA","type":"earn","amount":15000,
            "currency":"USD","text":"client payment","tags":[],"pinned":false,
            "source":"web","created_at":"2026-12-14T09:00:00.000000Z",
            "updated_at":"2026-12-14T09:00:00.000000Z","deleted":false},
           {"id":"bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb","type":"note","amount":null,
            "currency":"USD","text":"My day — went well","tags":["journal"],
            "pinned":false,"source":"web","created_at":"2026-12-14T06:00:00Z",
            "updated_at":"2026-12-14T20:00:00.000000Z","deleted":false}],
         "journals":[
           {"date":"2026-12-14","entry_id":"bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb",
            "title":"My day","delta":{"ops":[{"insert":"went well\n"}]},
            "html":"<p>went well</p>","text":"went well",
            "created_at":"2026-12-14T19:00:00.000000Z",
            "updated_at":"2026-12-14T20:00:00.000000Z","share_enabled":true}]}
        """.trimIndent()
        val parsed = Transfer.parse(web)
        assertEquals(2, parsed.entries.size)
        assertEquals("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", parsed.entries[0].id)
        assertEquals(15000.0, parsed.entries[0].amount!!, 0.0)
        assertEquals(1, parsed.journals.size)
        assertEquals("went well", parsed.journals[0].text)
        assertFalse(parsed.journals[0].deleted)
        assertNull(parsed.currencyCode)
        // preview already in entries and matches journal: reconcile is a no-op
        val reconciled = Transfer.reconcilePreviews(parsed.entries, parsed.journals, "USD")
        val preview = reconciled.first { it.id == "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb" }
        assertEquals("My day — went well", preview.text)
        assertTrue(preview.isJournal)
    }

    @Test
    fun importMergeLastWriteWinsWithTombstones() {
        val local = listOf(
            entry("11111111-1111-1111-1111-111111111111", text = "local newer",
                updatedAt = "2026-12-15T12:00:00.000000Z"),
            entry("22222222-2222-2222-2222-222222222222", text = "alive",
                updatedAt = "2026-12-15T10:00:00.000000Z"),
        )
        val incoming = listOf(
            entry("11111111-1111-1111-1111-111111111111", text = "import older",
                updatedAt = "2026-12-15T11:00:00.000000Z"),
            entry("22222222-2222-2222-2222-222222222222", text = "alive",
                updatedAt = "2026-12-15T13:00:00.000000Z", deleted = true),
            entry("33333333-3333-3333-3333-333333333333", text = "brand new"),
        )
        val merged = Merger.mergeEntries(local, incoming).associateBy { it.id }
        assertEquals("local newer", merged["11111111-1111-1111-1111-111111111111"]!!.text)
        assertTrue(merged["22222222-2222-2222-2222-222222222222"]!!.deleted)
        assertEquals("brand new", merged["33333333-3333-3333-3333-333333333333"]!!.text)
    }

    @Test
    fun journalMergeAndPreviewReconcile() {
        val journal = Journal(
            date = "2026-12-15", entryId = "44444444-4444-4444-4444-444444444444",
            title = "T", text = "body text",
            createdAt = "2026-12-15T10:00:00.000000Z",
            updatedAt = "2026-12-15T11:00:00.000000Z", deleted = false,
        )
        // missing preview gets created
        var entries = Transfer.reconcilePreviews(emptyList(), listOf(journal), "USD")
        assertEquals(1, entries.size)
        assertEquals("T — body text", entries[0].text)
        assertEquals("2026-12-15", entries[0].journalDate)
        // deleted journal tombstones the preview
        val tombstone = journal.copy(
            title = "", text = "", deleted = true,
            updatedAt = "2026-12-15T12:00:00.000000Z",
        )
        val mergedJournals = Merger.mergeJournals(listOf(journal), listOf(tombstone))
        assertTrue(mergedJournals[0].deleted)
        entries = Transfer.reconcilePreviews(entries, mergedJournals, "USD")
        assertTrue(entries[0].deleted)
        // older alive journal does not resurrect
        val remerged = Merger.mergeJournals(mergedJournals, listOf(journal))
        assertTrue(remerged[0].deleted)
    }

    @Test
    fun parseRejectsNonAkashaFiles() {
        for (bad in listOf("not json", "{}", """{"app":"other","entries":[]}""")) {
            try {
                Transfer.parse(bad)
                fail("should have thrown for: $bad")
            } catch (e: IllegalArgumentException) {
                // expected
            }
        }
    }
}
