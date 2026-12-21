package app.akasha.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import app.akasha.data.Repo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    repo: Repo,
    onDismiss: () -> Unit,
    onCurrencyChanged: () -> Unit,
    onToast: (String) -> Unit,
) {
    var symbol by remember { mutableStateOf(repo.prefs.currencySymbol) }
    var code by remember { mutableStateOf(repo.prefs.currencyCode) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = repo.exportJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(json.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("can't open file")
                }
                onToast("Export saved")
            } catch (e: Exception) {
                onToast("Export failed: ${e.message ?: "unknown error"}")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use {
                        it.readBytes().toString(Charsets.UTF_8)
                    } ?: throw IllegalStateException("can't open file")
                }
                val result = repo.importJson(json)
                symbol = repo.prefs.currencySymbol
                code = repo.prefs.currencyCode
                onCurrencyChanged()
                onToast(
                    "Imported: ${result.entriesChanged} entries, " +
                        "${result.journalsChanged} journals updated"
                )
            } catch (e: Exception) {
                onToast("Import failed: ${e.message ?: "unknown error"}")
            }
        }
    }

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
            Text("⚙ Settings", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Ak.ink)
            Spacer(Modifier.height(18.dp))

            Text("Currency", color = Ak.faint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(84.dp)) {
                    GlassTextField(
                        value = symbol, onValueChange = { symbol = it },
                        placeholder = "$",
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    GlassTextField(
                        value = code, onValueChange = { code = it },
                        placeholder = "USD",
                    )
                }
                Spacer(Modifier.width(10.dp))
                PillButton("Save", primary = true) {
                    val s = symbol.trim().ifBlank { "$" }
                    val c = code.trim().uppercase().ifBlank { "USD" }
                    repo.prefs.currencySymbol = s
                    repo.prefs.currencyCode = c
                    symbol = s
                    code = c
                    onCurrencyChanged()
                    onToast("Currency saved")
                }
            }
            Spacer(Modifier.height(20.dp))

            Text("Backup & migration", color = Ak.faint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Export saves everything to a JSON file. Import merges a file " +
                    "back in — including an export from web Akasha — without " +
                    "duplicating entries.",
                color = Ak.muted, fontSize = 13.sp, lineHeight = 18.sp,
            )
            Spacer(Modifier.height(12.dp))
            GhostButton("Export JSON") {
                val name = "akasha-export-" +
                    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + ".json"
                exportLauncher.launch(name)
            }
            Spacer(Modifier.height(10.dp))
            GhostButton("Import JSON") {
                importLauncher.launch(arrayOf("*/*"))
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Akasha Android v2.0.0 · standalone: no account, no server, " +
                    "no network. Everything lives on this phone — export " +
                    "regularly to keep a backup.",
                color = Ak.faint, fontSize = 12.sp, lineHeight = 17.sp,
            )
        }
    }
}
