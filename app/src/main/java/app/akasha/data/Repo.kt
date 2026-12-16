package app.akasha.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * Standalone, local-only repository. Room on this phone is the only store:
 * no account, no server, no sync. Export/import JSON is the backup and
 * migration path (import merges by UUID + updated_at, last-write-wins).
 */
class Repo(context: Context) {
    val prefs = Prefs(context)
    private val db = AkashaDb.get(context)

    val entries: Flow<List<Entry>> = db.entries().observeVisible()

    // ---------- capture / edit ----------

    suspend fun saveMoney(type: String, amount: Double, note: String) {
        db.entries().upsert(Entry.newMoney(type, amount, note, prefs.currencyCode))
        prefs.lastDirection = type
    }

    suspend fun saveNote(text: String, category: String?, pinned: Boolean) {
        db.entries().upsert(Entry.newNote(text, category, pinned, prefs.currencyCode))
    }

    suspend fun updateEntry(entry: Entry, text: String, amount: Double?, pinned: Boolean) {
        db.entries().upsert(
            entry.copy(
                text = text.trim(),
                amount = if (entry.isMoney) amount else null,
                pinned = pinned,
                updatedAt = TimeUtil.bumpAfter(entry.updatedAt),
            )
        )
    }

    suspend fun deleteEntry(entry: Entry) {
        db.entries().upsert(
            entry.copy(deleted = true, updatedAt = TimeUtil.bumpAfter(entry.updatedAt))
        )
    }

    // ---------- journal ----------

    suspend fun journal(date: String): Journal? =
        db.journals().byDate(date)?.takeIf { !it.deleted }

    /** Autosave. Blank title+text deletes the journal (tombstone kept). */
    suspend fun saveJournal(date: String, title: String, text: String) {
        if (title.isBlank() && text.isBlank()) {
            deleteJournal(date)
            return
        }
        val prev = db.journals().byDate(date)
        val now = TimeUtil.bumpAfter(prev?.updatedAt ?: "")
        val journal = Journal(
            date = date,
            entryId = prev?.entryId?.ifBlank { null } ?: UUID.randomUUID().toString(),
            title = title.trim(),
            text = text,
            createdAt = prev?.createdAt?.ifBlank { null } ?: now,
            updatedAt = now,
            deleted = false,
        )
        db.journals().upsert(journal)
        val existingPreview = db.entries().byId(journal.entryId)
        db.entries().upsert(Transfer.previewEntry(journal, existingPreview, prefs.currencyCode))
    }

    suspend fun deleteJournal(date: String) {
        val prev = db.journals().byDate(date) ?: return
        if (prev.deleted) return
        val tombstone = prev.copy(
            title = "", text = "",
            updatedAt = TimeUtil.bumpAfter(prev.updatedAt),
            deleted = true,
        )
        db.journals().upsert(tombstone)
        val existingPreview = db.entries().byId(tombstone.entryId)
        if (existingPreview != null) {
            db.entries().upsert(
                Transfer.previewEntry(tombstone, existingPreview, prefs.currencyCode)
            )
        }
    }

    // ---------- export / import ----------

    suspend fun exportJson(): String = Transfer.buildExport(
        entries = db.entries().all(),
        journals = db.journals().all(),
        currencyCode = prefs.currencyCode,
        currencySymbol = prefs.currencySymbol,
    )

    data class ImportResult(val entriesChanged: Int, val journalsChanged: Int)

    /** Merge an export file (web or this app) into local data, LWW. */
    suspend fun importJson(json: String): ImportResult {
        val parsed = Transfer.parse(json)
        val localEntries = db.entries().all()
        val localJournals = db.journals().all()
        val mergedJournals = Merger.mergeJournals(localJournals, parsed.journals)
        val mergedEntries = Transfer.reconcilePreviews(
            Merger.mergeEntries(localEntries, parsed.entries),
            mergedJournals,
            prefs.currencyCode,
        )
        db.entries().upsertAll(mergedEntries)
        db.journals().upsertAll(mergedJournals)
        parsed.currencyCode?.let { prefs.currencyCode = it }
        parsed.currencySymbol?.let { prefs.currencySymbol = it }

        val localEntryById = localEntries.associateBy { it.id }
        val entriesChanged = mergedEntries.count { localEntryById[it.id] != it }
        val localJournalByDate = localJournals.associateBy { it.date }
        val journalsChanged = mergedJournals.count { localJournalByDate[it.date] != it }
        return ImportResult(entriesChanged, journalsChanged)
    }
}
