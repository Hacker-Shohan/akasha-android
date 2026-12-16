package app.akasha.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import app.akasha.data.Repo
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Daily journal, plain text. Autosaves to the local database on every
 * keystroke pause. Standalone: nothing leaves the phone.
 */
@Composable
fun JournalScreen(
    repo: Repo,
    date: String,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    var title by remember(date) { mutableStateOf("") }
    var text by remember(date) { mutableStateOf("") }
    var loaded by remember(date) { mutableStateOf(false) }
    var status by remember(date) { mutableStateOf("") }
    var confirmDelete by remember(date) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(date) {
        val j = repo.journal(date)
        title = j?.title ?: ""
        text = j?.text ?: ""
        loaded = true
        status = if (j != null) "Saved" else ""
    }

    // Debounced autosave after edits.
    LaunchedEffect(title, text, loaded) {
        if (!loaded) return@LaunchedEffect
        delay(900)
        val local = repo.journal(date)
        if (local != null && local.title == title.trim() && local.text == text) {
            return@LaunchedEffect
        }
        if (title.isBlank() && text.isBlank() && local == null) return@LaunchedEffect
        repo.saveJournal(date, title, text)
        status = if (title.isBlank() && text.isBlank()) "" else "Saved"
    }

    val prettyDate = remember(date) {
        try {
            LocalDate.parse(date)
                .format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH))
        } catch (e: Exception) {
            date
        }
    }
    val words = remember(text) {
        text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }

    Column(
        Modifier.fillMaxSize().imePadding().navigationBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillButton("‹ Back") { onBack() }
            Text(status, color = Ak.faint, fontSize = 12.sp)
        }
        Spacer(Modifier.height(14.dp))
        Text("📔 Daily journal", color = Ak.ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text(prettyDate, color = Ak.muted, fontSize = 14.sp)
        Spacer(Modifier.height(16.dp))

        if (!loaded) {
            CircularProgressIndicator(
                color = Ak.accent,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 40.dp),
            )
            return@Column
        }

        GlassCard(Modifier.fillMaxWidth().weight(1f), RoundedCornerShape(24.dp)) {
            Column(
                Modifier.padding(16.dp).verticalScroll(rememberScrollState())
            ) {
                GlassTextField(
                    value = title, onValueChange = { title = it },
                    placeholder = "Title (optional)", fontSize = 18.sp,
                )
                Spacer(Modifier.height(12.dp))
                GlassTextField(
                    value = text, onValueChange = { text = it },
                    placeholder = "Dear journal — today…",
                    singleLine = false, minLines = 12, fontSize = 16.sp,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("$words words", color = Ak.faint, fontSize = 12.sp)
            if (title.isNotBlank() || text.isNotBlank()) {
                if (!confirmDelete) {
                    PillButton("🗑 Delete") { confirmDelete = true }
                } else {
                    PillButton("Tap again to delete") {
                        scope.launch {
                            repo.deleteJournal(date)
                            onToast("Journal deleted")
                            onBack()
                        }
                    }
                }
            }
        }
    }
}
