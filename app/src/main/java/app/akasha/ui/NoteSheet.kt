package app.akasha.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import app.akasha.data.Categories
import app.akasha.data.Repo
import app.akasha.data.TimeUtil

/** Note button sheet: 4 category tiles -> capture. Journal tile opens journal. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteSheet(
    repo: Repo,
    onDismiss: () -> Unit,
    onOpenJournal: (String) -> Unit,
    onToast: (String) -> Unit,
) {
    var selected by remember { mutableStateOf<Categories.Cat?>(null) }
    var text by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    // Writing area wins: when a category is picked / keyboard opens,
    // scroll so the text field + Save sit fully above the keyboard.
    LaunchedEffect(selected, imeVisible) {
        if (selected != null) scrollState.animateScrollTo(scrollState.maxValue)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF101736),
        contentColor = Ak.ink,
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().navigationBarsPadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp).padding(bottom = 20.dp)
        ) {
            Text("✎ New note", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Ak.ink)
            Spacer(Modifier.height(16.dp))
            // 2x2 tiles
            Categories.all.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { cat ->
                        val on = selected?.key == cat.key
                        val shape = RoundedCornerShape(22.dp)
                        Box(
                            Modifier.weight(1f).clip(shape)
                                .background(
                                    if (on) Brush.linearGradient(
                                        listOf(
                                            Ak.accent.copy(alpha = 0.55f),
                                            Ak.accentDeep.copy(alpha = 0.35f),
                                        )
                                    ) else Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.13f),
                                            Color.White.copy(alpha = 0.05f),
                                        )
                                    )
                                )
                                .border(
                                    1.dp,
                                    if (on) Ak.accent.copy(alpha = 0.7f)
                                    else Color.White.copy(alpha = 0.20f),
                                    shape,
                                )
                                .clickable {
                                    if (cat.key == "journal") {
                                        onDismiss()
                                        onOpenJournal(TimeUtil.todayStr())
                                    } else {
                                        selected = cat
                                    }
                                }
                                .padding(if (imeVisible) 10.dp else 16.dp)
                        ) {
                            Column {
                                Text(cat.icon, fontSize = if (imeVisible) 18.sp else 26.sp)
                                Spacer(Modifier.height(8.dp))
                                Text(cat.label, color = Ak.ink, fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold)
                                if (!imeVisible) {
                                    Text(cat.sub, color = Ak.muted, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            val cat = selected
            if (cat != null) {
                Text(
                    when (cat.key) {
                        "important" -> "⭐ Important — this gets pinned so you see it again."
                        "memory" -> "🧠 Memory — a moment worth keeping, pinned."
                        else -> "💭 Random thoughts — what is on your mind?"
                    },
                    color = Ak.muted, fontSize = 14.sp,
                )
                Spacer(Modifier.height(10.dp))
                GlassTextField(
                    value = text, onValueChange = { text = it },
                    placeholder = when (cat.key) {
                        "important" -> "The thing you must not forget…"
                        "memory" -> "What happened? Who was there? How did it feel?"
                        else -> "Write it before it floats away…"
                    },
                    singleLine = false, minLines = 4,
                )
                Spacer(Modifier.height(14.dp))
                PrimaryButton("Save note", enabled = text.isNotBlank()) {
                    scope.launch {
                        repo.saveNote(text, cat.key, cat.pinned)
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToast(if (cat.pinned) "Saved ★ pinned" else "Note saved")
                        onDismiss()
                    }
                }
            }
        }
    }
}

