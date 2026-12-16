package app.akasha.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Export / import JSON. One format, shared with web Akasha:
 *   {"app":"akasha","exported_at":...,"entries":[...],"journals":[...]}
 * Entry objects match the web export exactly. Journal objects carry
 * date/entry_id/title/text/created_at/updated_at; web exports also include
 * delta/html/share fields, which import ignores (plain text is kept).
 * This app's export adds currency/currency_symbol and a journal "deleted"
 * tombstone flag; import accepts files with or without them, so a web
 * export imports cleanly and this app's export round-trips.
 */
object Transfer {

    data class Parsed(
        val entries: List<Entry>,
        val journals: List<Journal>,
        val currencyCode: String?,
        val currencySymbol: String?,
    )

    private val dateRe = Regex("""\d{4}-\d{2}-\d{2}""")

    fun buildExport(
        entries: List<Entry>,
        journals: List<Journal>,
        currencyCode: String,
        currencySymbol: String,
        exportedAt: String = TimeUtil.nowIso(),
    ): String {
        val root = JSONObject()
        root.put("app", "akasha")
        root.put("exported_at", exportedAt)
        root.put("currency", currencyCode)
        root.put("currency_symbol", currencySymbol)
        root.put("entries", JSONArray().apply {
            entries.sortedBy { it.createdAt }.forEach { put(it.toJson()) }
        })
        root.put("journals", JSONArray().apply {
            journals.sortedBy { it.date }.forEach { j ->
                put(JSONObject().apply {
                    put("date", j.date)
                    put("entry_id", j.entryId)
                    put("title", j.title)
                    put("text", j.text)
                    put("created_at", j.createdAt)
                    put("updated_at", j.updatedAt)
                    put("deleted", j.deleted)
                })
            }
        })
        return root.toString(2)
    }

    /** Parse an export file. Throws IllegalArgumentException if it isn't one. */
    fun parse(json: String): Parsed {
        val root = try {
            JSONObject(json)
        } catch (e: Exception) {
            throw IllegalArgumentException("Not a valid Akasha export file.")
        }
        val app = root.optString("app", "")
        if (app.isNotEmpty() && app != "akasha") {
            throw IllegalArgumentException("Not an Akasha export (app=\"$app\").")
        }
        val entriesArr = root.optJSONArray("entries")
        val journalsArr = root.optJSONArray("journals")
        if (entriesArr == null && journalsArr == null) {
            throw IllegalArgumentException("Not a valid Akasha export file.")
        }
        val entries = mutableListOf<Entry>()
        if (entriesArr != null) {
            for (i in 0 until entriesArr.length()) {
                val o = entriesArr.optJSONObject(i) ?: continue
                if (o.optString("id").isBlank()) continue
                try {
                    entries.add(Entry.fromJson(o))
                } catch (e: Exception) {
                    // skip malformed entry, keep importing the rest
                }
            }
        }
        val journals = mutableListOf<Journal>()
        if (journalsArr != null) {
            for (i in 0 until journalsArr.length()) {
                val o = journalsArr.optJSONObject(i) ?: continue
                val date = o.optString("date")
                if (!dateRe.matches(date)) continue
                val updated = o.optString("updated_at").ifBlank { "${date}T06:00:00.000000Z" }
                journals.add(
                    Journal(
                        date = date,
                        entryId = o.optString("entry_id").lowercase()
                            .ifBlank { UUID.randomUUID().toString() },
                        title = o.optString("title", ""),
                        text = o.optString("text", ""),
                        createdAt = o.optString("created_at").ifBlank { updated },
                        updatedAt = updated,
                        deleted = o.optBoolean("deleted", false),
                    )
                )
            }
        }
        return Parsed(
            entries = entries,
            journals = journals,
            currencyCode = root.optString("currency").ifBlank { null },
            currencySymbol = root.optString("currency_symbol").ifBlank { null },
        )
    }

    /** Timeline preview entry for a journal, same shape web Akasha creates. */
    fun previewEntry(journal: Journal, existing: Entry?, currency: String): Entry {
        val collapsed = journal.text.replace(Regex("\\s+"), " ").trim()
        val preview = ((if (journal.title.isNotBlank()) journal.title + " — " else "") +
            collapsed.take(280)).take(1000)
        return Entry(
            id = journal.entryId,
            type = "note",
            amount = null,
            currency = existing?.currency ?: currency,
            text = preview,
            tagsJson = JSONArray(listOf("journal")).toString(),
            pinned = false,
            source = existing?.source ?: "app",
            createdAt = existing?.createdAt ?: "${journal.date}T06:00:00Z",
            updatedAt = journal.updatedAt,
            deleted = journal.deleted,
        )
    }

    /**
     * Make timeline previews match journals after a merge: create missing
     * previews, refresh stale ones, tombstone previews of deleted journals.
     * A preview newer than its journal (edited elsewhere) is left alone.
     */
    fun reconcilePreviews(
        entries: List<Entry>,
        journals: List<Journal>,
        currency: String,
    ): List<Entry> {
        val byId = entries.associateBy { it.id }.toMutableMap()
        for (j in journals) {
            val existing = byId[j.entryId]
            when {
                existing == null -> if (!j.deleted) {
                    byId[j.entryId] = previewEntry(j, null, currency)
                }
                j.updatedAt >= existing.updatedAt ->
                    byId[j.entryId] = previewEntry(j, existing, currency)
            }
        }
        return byId.values.toList()
    }
}
