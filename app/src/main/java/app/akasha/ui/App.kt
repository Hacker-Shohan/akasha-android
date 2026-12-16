package app.akasha.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import app.akasha.data.Repo

sealed interface Screen {
    data object Home : Screen
    data object Index : Screen
    data class Journal(val date: String) : Screen
}

@Composable
fun AkashaApp(repo: Repo) {
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var showNoteSheet by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    val entries by repo.entries.collectAsState(initial = emptyList())
    var symbol by remember { mutableStateOf(repo.prefs.currencySymbol) }

    fun showToast(msg: String) { toast = msg }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2600)
            toast = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        AuroraBackground()

        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // ---- header ----
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Akasha", color = Ak.ink, fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(if (screen == Screen.Index) "Home" else "Index") {
                        screen = if (screen == Screen.Index) Screen.Home else Screen.Index
                    }
                    PillButton("✎ Note", primary = true) { showNoteSheet = true }
                    CircleButton("⚙") { showSettings = true }
                }
            }

            when (val s = screen) {
                Screen.Home -> HomeScreen(repo, entries, symbol, ::showToast)
                Screen.Index -> IndexScreen(
                    repo = repo, entries = entries, symbol = symbol,
                    onOpenJournal = { screen = Screen.Journal(it) },
                    onToast = ::showToast,
                )
                is Screen.Journal -> JournalScreen(
                    repo = repo, date = s.date,
                    onBack = { screen = Screen.Index },
                    onToast = ::showToast,
                )
            }
        }

        BackHandler(enabled = screen != Screen.Home) {
            screen = Screen.Home
        }

        // ---- toast ----
        AnimatedVisibility(
            visible = toast != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp),
        ) {
            val shape = RoundedCornerShape(999.dp)
            Box(
                Modifier.clip(shape)
                    .background(Color(0xFF141A38).copy(alpha = 0.92f))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), shape)
                    .padding(horizontal = 20.dp, vertical = 11.dp)
            ) {
                Text(
                    toast ?: "", color = Color.White, fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    if (showNoteSheet) {
        NoteSheet(
            repo = repo,
            onDismiss = { showNoteSheet = false },
            onOpenJournal = { screen = Screen.Journal(it) },
            onToast = ::showToast,
        )
    }
    if (showSettings) {
        SettingsSheet(
            repo = repo,
            onDismiss = { showSettings = false },
            onCurrencyChanged = { symbol = repo.prefs.currencySymbol },
            onToast = ::showToast,
        )
    }
    Spacer(Modifier.height(0.dp))
}
