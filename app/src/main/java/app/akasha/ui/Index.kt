package app.akasha.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import app.akasha.data.Categories
import app.akasha.data.Entry
import app.akasha.data.MoneyFmt
import app.akasha.data.Repo
import app.akasha.data.TimeUtil
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private sealed interface Filter {
    data object Notes : Filter
    data object Money : Filter
    data object Pinned : Filter
    data class Cat(val key: String) : Filter
}

@Composable
fun IndexScreen(
    repo: Repo,
    entries: List<Entry>,
    symbol: String,
    onOpenJournal: (String) -> Unit,
    onToast: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<Filter>(Filter.Notes) }
    var selected by remember { mutableStateOf<Entry?>(null) }

    val counts = remember(entries) {
        Categories.all.associate { c -> c.key to entries.count { it.tags.contains(c.key) } }
    }

    val visible = remember(entries, query, filter) {
        val q = query.trim().lowercase()
        entries.filter { e ->
            val filterOk = when (val f = filter) {
                Filter.Notes -> e.type == "note"
                Filter.Money -> e.isMoney
                Filter.Pinned -> e.pinned
                is Filter.Cat -> e.tags.contains(f.key)
            }
            val queryOk = q.isEmpty() ||
                e.text.lowercase().contains(q) ||
                e.tags.any { it.lowercase().contains(q) } ||
                (e.amount?.toString()?.contains(q) == true)
            filterOk && queryOk
        }
    }

    val grouped = remember(visible) {
        visible.groupBy { TimeUtil.localMonth(it.createdAt) }
            .toSortedMap(Comparator { a, b -> compareValues(b, a) })
            .map { (month, monthEntries) ->
                month to monthEntries.groupBy { TimeUtil.localDate(it.createdAt) }
                    .toSortedMap(Comparator { a, b -> compareValues(b, a) })
            }
    }

    Column(Modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            GlassTextField(
                value = query, onValueChange = { query = it },
                placeholder = "Search notes, money, tags…",
            )
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip("Notes", filter == Filter.Notes) { filter = Filter.Notes }
                FilterChip("Money", filter == Filter.Money) { filter = Filter.Money }
                FilterChip("★ Pinned", filter == Filter.Pinned) { filter = Filter.Pinned }
                Categories.all.forEach { c ->
                    FilterChip(
                        "${c.icon} ${c.label.substringBefore(' ')} ${counts[c.key] ?: 0}",
                        filter == Filter.Cat(c.key),
                    ) { filter = Filter.Cat(c.key) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        if (visible.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (entries.isEmpty()) "Nothing here yet." else "No matches.",
                    color = Ak.faint, fontSize = 15.sp,
                )
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                grouped.forEach { (month, days) ->
                    item(key = "m-$month") {
                        Text(
                            month?.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
                                ?: "Unknown",
                            color = Ak.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(top = 14.dp, bottom = 2.dp),
                        )
                    }
                    days.forEach { (day, dayEntries) ->
                        item(key = "d-$day") {
                            Text(
                                dayLabel(day),
                                color = Ak.faint, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                        items(dayEntries, key = { it.id }) { entry ->
                            EntryRow(entry, symbol) {
                                if (entry.isJournal) onOpenJournal(entry.journalDate)
                                else selected = entry
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    selected?.let { entry ->
        // Re-read latest copy so edits reflect immediately.
        val current = entries.firstOrNull { it.id == entry.id } ?: entry
        EntryDetailSheet(
            repo = repo, entry = current, symbol = symbol,
            onDismiss = { selected = null },
            onToast = onToast,
        )
    }
}

private fun dayLabel(day: LocalDate?): String {
    if (day == null) return "Unknown day"
    val today = LocalDate.now()
    return when (day) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> day.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH))
    }
}

@Composable
private fun FilterChip(label: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        Modifier.clip(shape)
            .background(if (on) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.10f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            label,
            color = if (on) Color(0xFF141A38) else Ak.muted,
            fontSize = 13.sp, fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun EntryRow(entry: Entry, symbol: String, onClick: () -> Unit) {
    val cat = Categories.of(entry)
    GlassCard(Modifier.fillMaxWidth().clickable { onClick() }, RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 13.dp)) {
            if (cat != null || entry.pinned) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (cat != null) {
                        val shape = RoundedCornerShape(999.dp)
                        Box(
                            Modifier.clip(shape)
                                .background(Ak.accent.copy(alpha = 0.18f))
                                .border(1.dp, Ak.accent.copy(alpha = 0.35f), shape)
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                "${cat.icon} ${cat.label}",
                                color = Color(0xFFCDD6FF), fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    if (entry.pinned) {
                        Text("★ REMEMBER", color = Color(0xFFFFD166), fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold)
                    }
                }
                Spacer(Modifier.height(7.dp))
            }
            if (entry.isMoney) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        MoneyFmt.signed(symbol, entry.type, entry.amount ?: 0.0),
                        color = if (entry.type == "earn") Ak.earn else Ak.spend,
                        fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                    )
                    Text(timeLabel(entry), color = Ak.faint, fontSize = 12.sp)
                }
                if (entry.text.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(entry.text, color = Ak.muted, fontSize = 14.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Text(
                    entry.text, color = Ak.ink, fontSize = 15.sp, lineHeight = 21.sp,
                    maxLines = 4, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(5.dp))
                Text(timeLabel(entry), color = Ak.faint, fontSize = 12.sp)
            }
        }
    }
}

private fun timeLabel(entry: Entry): String {
    val instant = TimeUtil.parse(entry.createdAt) ?: return ""
    val zoned = instant.atZone(java.time.ZoneId.systemDefault())
    return zoned.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryDetailSheet(
    repo: Repo,
    entry: Entry,
    symbol: String,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    var text by remember(entry.id) { mutableStateOf(entry.text) }
    var amountText by remember(entry.id) {
        mutableStateOf(entry.amount?.let { MoneyFmt.amount(it).replace(",", "") } ?: "")
    }
    var pinned by remember(entry.id) { mutableStateOf(entry.pinned) }
    var confirmDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val cat = Categories.of(entry)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF101736),
        contentColor = Ak.ink,
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 20.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    when {
                        cat != null -> "${cat.icon} ${cat.label}"
                        entry.isMoney -> if (entry.type == "earn") "Earned" else "Spent"
                        else -> "Note"
                    },
                    fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Ak.ink,
                )
                Text(
                    dateTimeLabel(entry), color = Ak.faint, fontSize = 12.sp,
                )
            }
            Spacer(Modifier.height(14.dp))
            if (entry.isMoney) {
                Text(
                    MoneyFmt.signed(symbol, entry.type, entry.amount ?: 0.0),
                    color = if (entry.type == "earn") Ak.earn else Ak.spend,
                    fontSize = 36.sp, fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.height(12.dp))
                Text("Amount", color = Ak.faint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                GlassTextField(
                    value = amountText,
                    onValueChange = { v -> amountText = v.filter { it.isDigit() || it == '.' } },
                    placeholder = "Amount", fontSize = 20.sp,
                )
                Spacer(Modifier.height(12.dp))
            }
            Text(
                if (entry.isMoney) "Note" else "Text",
                color = Ak.faint, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            GlassTextField(
                value = text, onValueChange = { text = it },
                placeholder = "…", singleLine = false, minLines = 3,
            )
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clickable { pinned = !pinned }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (pinned) "★" else "☆", color = Color(0xFFFFD166), fontSize = 22.sp)
                Spacer(Modifier.width(10.dp))
                Text("Pinned — remember this", color = Ak.ink, fontSize = 15.sp)
            }
            if (entry.tags.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    entry.tags.joinToString("  ") { "#$it" },
                    color = Ak.faint, fontSize = 13.sp,
                )
            }
            Spacer(Modifier.height(18.dp))
            PrimaryButton("Save changes") {
                val amt = amountText.toDoubleOrNull()
                if (entry.isMoney && (amt == null || amt <= 0)) {
                    onToast("Amount must be above zero")
                    return@PrimaryButton
                }
                if (!entry.isMoney && text.isBlank()) {
                    onToast("Note text can't be empty")
                    return@PrimaryButton
                }
                scope.launch {
                    repo.updateEntry(entry, text, amt, pinned)
                    onToast("Saved")
                    onDismiss()
                }
            }
            Spacer(Modifier.height(10.dp))
            if (!confirmDelete) {
                GhostButton("Delete", danger = true) { confirmDelete = true }
            } else {
                PrimaryButton("Tap again to delete", danger = true) {
                    scope.launch {
                        repo.deleteEntry(entry)
                        onToast("Deleted")
                        onDismiss()
                    }
                }
            }
        }
    }
}

private fun dateTimeLabel(entry: Entry): String {
    val instant = TimeUtil.parse(entry.createdAt) ?: return ""
    val zoned = instant.atZone(java.time.ZoneId.systemDefault())
    return zoned.format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH))
}
