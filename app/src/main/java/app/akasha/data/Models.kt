package app.akasha.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/**
 * One Akasha entry. Timestamps are fixed-width UTC ISO strings
 * ("2026-12-15T10:00:00.000000Z") so string comparison is chronological
 * comparison. Same shape as the web Akasha export, for import/export.
 */
@Entity(tableName = "entries")
data class Entry(
    @PrimaryKey val id: String,
    val type: String, // note | spend | earn
    val amount: Double?,
    val currency: String,
    val text: String,
    val tagsJson: String, // JSON array string
    val pinned: Boolean,
    val source: String,
    val createdAt: String,
    val updatedAt: String,
    val deleted: Boolean,
) {
    val tags: List<String>
        get() = try {
            val arr = JSONArray(tagsJson)
            List(arr.length()) { arr.optString(it) }
        } catch (e: Exception) {
            emptyList()
        }

    val isMoney: Boolean get() = type == "spend" || type == "earn"
    val isJournal: Boolean get() = type == "note" && tags.contains("journal")

    /** Journal date for a journal preview entry (created_at is stamped
     *  "<date>T06:00:00Z", so the UTC date is the journal date). */
    val journalDate: String get() = createdAt.take(10)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type)
        if (amount == null) put("amount", JSONObject.NULL) else put("amount", amount)
        put("currency", currency)
        put("text", text)
        put("tags", JSONArray(tags))
        put("pinned", pinned)
        put("source", source)
        put("created_at", createdAt)
        put("updated_at", updatedAt)
        put("deleted", deleted)
    }

    companion object {
        fun fromJson(o: JSONObject): Entry {
            val tagsArr = o.optJSONArray("tags") ?: JSONArray()
            return Entry(
                id = o.getString("id").lowercase(),
                type = o.optString("type", "note"),
                amount = if (o.isNull("amount")) null else o.optDouble("amount"),
                currency = o.optString("currency", "USD"),
                text = o.optString("text", ""),
                tagsJson = tagsArr.toString(),
                pinned = o.optBoolean("pinned", false),
                source = o.optString("source", "app"),
                createdAt = o.optString("created_at", ""),
                updatedAt = o.optString("updated_at", ""),
                deleted = o.optBoolean("deleted", false),
            )
        }

        fun newNote(text: String, category: String?, pinned: Boolean, currency: String): Entry {
            val now = TimeUtil.nowIso()
            return Entry(
                id = UUID.randomUUID().toString(),
                type = "note", amount = null, currency = currency,
                text = text.trim(),
                tagsJson = JSONArray(if (category != null) listOf(category) else emptyList<String>()).toString(),
                pinned = pinned, source = "app",
                createdAt = now, updatedAt = now, deleted = false,
            )
        }

        fun newMoney(type: String, amount: Double, note: String, currency: String): Entry {
            val now = TimeUtil.nowIso()
            return Entry(
                id = UUID.randomUUID().toString(),
                type = type, amount = amount, currency = currency,
                text = note.trim(), tagsJson = "[]",
                pinned = false, source = "app",
                createdAt = now, updatedAt = now, deleted = false,
            )
        }
    }
}

@Entity(tableName = "journals")
data class Journal(
    @PrimaryKey val date: String, // YYYY-MM-DD
    val entryId: String, // id of the journal preview entry in the timeline
    val title: String,
    val text: String,
    val createdAt: String,
    val updatedAt: String,
    val deleted: Boolean = false, // tombstone, so imports don't resurrect it
)

object TimeUtil {
    private val fmt: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'", Locale.US)
            .withZone(ZoneId.of("UTC"))

    fun nowIso(): String = fmt.format(Instant.now())

    fun parse(iso: String): Instant? = try {
        // Export format has 6 fractional digits; Instant.parse handles it.
        Instant.parse(iso)
    } catch (e: Exception) {
        try {
            Instant.from(DateTimeFormatter.ISO_OFFSET_DATE_TIME.parse(iso))
        } catch (e2: Exception) {
            null
        }
    }

    fun localDate(iso: String, zone: ZoneId = ZoneId.systemDefault()): LocalDate? =
        parse(iso)?.atZone(zone)?.toLocalDate()

    fun localMonth(iso: String, zone: ZoneId = ZoneId.systemDefault()): YearMonth? =
        localDate(iso, zone)?.let { YearMonth.from(it) }

    fun todayStr(zone: ZoneId = ZoneId.systemDefault()): String =
        LocalDate.now(zone).toString()

    /** Ensure strictly-increasing updated_at for rapid local edits. */
    fun bumpAfter(prevIso: String): String {
        val now = nowIso()
        if (now > prevIso) return now
        val prev = parse(prevIso) ?: return now
        return fmt.format(prev.plusMillis(1))
    }
}

/**
 * Last-write-wins merge used by import: the copy with the newer updated_at
 * wins; ties keep the existing local copy. Tombstones (deleted=true) merge
 * like any other version, so a newer delete beats an older alive copy.
 */
object Merger {
    fun winner(existing: Entry?, incoming: Entry): Entry? = when {
        existing == null -> incoming
        incoming.updatedAt > existing.updatedAt -> incoming
        else -> null
    }

    fun mergeEntries(local: List<Entry>, incoming: List<Entry>): List<Entry> {
        val byId = local.associateBy { it.id }.toMutableMap()
        for (inc in incoming) {
            winner(byId[inc.id], inc)?.let { byId[inc.id] = it }
        }
        return byId.values.toList()
    }

    fun mergeJournals(local: List<Journal>, incoming: List<Journal>): List<Journal> {
        val byDate = local.associateBy { it.date }.toMutableMap()
        for (inc in incoming) {
            val loc = byDate[inc.date]
            if (loc == null || inc.updatedAt > loc.updatedAt) byDate[inc.date] = inc
        }
        return byDate.values.toList()
    }
}

object MoneyFmt {
    /** 1234.5 -> "1,234.50"; whole numbers drop the decimals ("450"). */
    fun amount(v: Double): String {
        val abs = kotlin.math.abs(v)
        return if (abs == abs.toLong().toDouble() && abs < 1e15) {
            String.format(Locale.US, "%,d", abs.toLong())
        } else {
            String.format(Locale.US, "%,.2f", abs)
        }
    }

    fun signed(symbol: String, type: String, v: Double): String =
        (if (type == "earn") "+" else "−") + symbol + amount(v)

    fun net(symbol: String, v: Double): String = when {
        v > 0 -> "+" + symbol + amount(v)
        v < 0 -> "−" + symbol + amount(v)
        else -> symbol + "0"
    }
}

object Categories {
    data class Cat(val key: String, val icon: String, val label: String, val sub: String, val pinned: Boolean)

    val all = listOf(
        Cat("random", "💭", "Random thoughts", "Whatever is on your mind", false),
        Cat("important", "⭐", "Important", "Must not forget · pinned", true),
        Cat("memory", "🧠", "Memory", "Worth remembering · pinned", true),
        Cat("journal", "📔", "Daily journal", "Today, in your words", false),
    )

    fun of(entry: Entry): Cat? = all.firstOrNull { entry.tags.contains(it.key) }
}
