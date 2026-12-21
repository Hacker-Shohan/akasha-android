package app.akasha.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import app.akasha.data.Entry
import app.akasha.data.MoneyFmt
import app.akasha.data.Repo
import app.akasha.data.TimeUtil
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    repo: Repo,
    entries: List<Entry>,
    symbol: String,
    onToast: (String) -> Unit,
) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    var direction by remember { mutableStateOf(repo.prefs.lastDirection) }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }

    val monthEntries = remember(entries, month) {
        entries.filter { TimeUtil.localMonth(it.createdAt) == month }
    }
    val earned = monthEntries.filter { it.type == "earn" }.sumOf { it.amount ?: 0.0 }
    val spent = monthEntries.filter { it.type == "spend" }.sumOf { it.amount ?: 0.0 }
    val net = earned - spent

    fun save() {
        val amt = amountText.replace(",", "").trim().toDoubleOrNull()
        val note = noteText.trim()
        scope.launch {
            when {
                amt != null && amt > 0 -> {
                    repo.saveMoney(direction, amt, note)
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToast(
                        "Saved ${MoneyFmt.signed(symbol, direction, amt)}" +
                            if (note.isNotEmpty()) " · $note" else ""
                    )
                    amountText = ""; noteText = ""
                }
                note.isNotEmpty() -> {
                    repo.saveNote(note, null, note.startsWith("★"))
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToast("Note saved")
                    amountText = ""; noteText = ""
                }
                else -> onToast("Type an amount or a note first")
            }
        }
    }

    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Column(Modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
        // ---- month hero (hidden while typing so the dock is never clipped) ----
        if (!imeVisible) {
        GlassCard(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            RoundedCornerShape(28.dp),
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    CircleButton("‹") { month = month.minusMonths(1) }
                    Text(
                        month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)),
                        color = Ak.ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                    )
                    CircleButton("›") { month = month.plusMonths(1) }
                }
                Spacer(Modifier.height(14.dp))
                Text("NET", color = Ak.faint, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    MoneyFmt.net(symbol, net),
                    color = when {
                        net > 0 -> Ak.earn
                        net < 0 -> Ak.spend
                        else -> Ak.ink
                    },
                    fontSize = 46.sp, fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Earned", color = Ak.faint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "+" + symbol + MoneyFmt.amount(earned),
                            color = Ak.earn, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Spent", color = Ak.faint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "−" + symbol + MoneyFmt.amount(spent),
                            color = Ak.spend, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                DailyBars(month, monthEntries)
            }
        }

        }
        Spacer(Modifier.weight(1f))

        // ---- capture dock ----
        GlassCard(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            RoundedCornerShape(28.dp),
        ) {
            Column(Modifier.padding(16.dp)) {
                DirectionSlider(direction) { direction = it }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1.15f)) {
                        GlassTextField(
                            value = amountText,
                            onValueChange = { v ->
                                amountText = v.filter { it.isDigit() || it == '.' || it == ',' }
                            },
                            placeholder = "Amount",
                            fontSize = 22.sp,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next
                            ),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(listOf(Ak.accent, Ak.accentDeep))
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            .clickable { save() }
                            .padding(horizontal = 24.dp, vertical = 16.dp)
                    ) {
                        Text("Save", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                GlassTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = "Quick note (optional) — rickshaw, Alfahmax payment…",
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                )
            }
        }
    }
}

@Composable
private fun DailyBars(month: YearMonth, entries: List<Entry>) {
    val daysInMonth = month.lengthOfMonth()
    val perDay = remember(entries, month) {
        val map = mutableMapOf<Int, Double>()
        for (e in entries) {
            if (!e.isMoney) continue
            val d = TimeUtil.localDate(e.createdAt) ?: continue
            val delta = if (e.type == "earn") (e.amount ?: 0.0) else -(e.amount ?: 0.0)
            map[d.dayOfMonth] = (map[d.dayOfMonth] ?: 0.0) + delta
        }
        map
    }
    val maxAbs = perDay.values.maxOfOrNull { abs(it) } ?: 0.0
    Row(
        Modifier.fillMaxWidth().height(44.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (day in 1..daysInMonth) {
            val v = perDay[day] ?: 0.0
            val frac = if (maxAbs > 0) (abs(v) / maxAbs).toFloat() else 0f
            val h = if (v == 0.0) 4.dp else (6 + 38 * frac).dp
            Box(
                Modifier.weight(1f).height(h)
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                        when {
                            v > 0 -> Ak.earn.copy(alpha = 0.85f)
                            v < 0 -> Ak.spend.copy(alpha = 0.85f)
                            else -> Color.White.copy(alpha = 0.14f)
                        }
                    )
            )
        }
    }
}

@Composable
private fun DirectionSlider(direction: String, onChange: (String) -> Unit) {
    var widthPx by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val target = if (direction == "earn") 1f else 0f
    val pos by animateFloatAsState(target, spring(dampingRatio = 0.72f, stiffness = 380f), label = "knob")
    val knobColors = if (direction == "earn")
        listOf(Color(0xFF5AF0B4), Color(0xFF14BE82))
    else
        listOf(Color(0xFFFF788C), Color(0xFFFF465F))

    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(Color.Black.copy(alpha = 0.28f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
            .padding(4.dp)
            .onSizeChanged { widthPx = it.width }
    ) {
        val knobWidthDp = with(density) { (widthPx / 2).toDp() }
        Box(
            Modifier
                .offset { IntOffset((pos * widthPx / 2).roundToInt(), 0) }
                .width(knobWidthDp)
                .height(46.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Brush.linearGradient(knobColors))
                .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
        )
        Row(Modifier.fillMaxWidth()) {
            listOf("spend" to "Spend", "earn" to "Earn").forEach { (key, label) ->
                Box(
                    Modifier.weight(1f).height(46.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onChange(key) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = if (direction == key) Color.White else Ak.muted,
                        fontSize = 16.sp, fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
