package id.septianadi27.komikbox.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.septianadi27.komikbox.app
import id.septianadi27.komikbox.data.ApiClient
import id.septianadi27.komikbox.data.AppSettings
import id.septianadi27.komikbox.ui.components.FilterChip
import kotlinx.coroutines.launch

private val AWAKE_OPTIONS = listOf(30 to "30 menit", 60 to "1 jam", 120 to "2 jam", 240 to "4 jam")

@Composable
fun SettingsDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.app
    val scope = rememberCoroutineScope()
    val s by app.settings.flow.collectAsState(initial = AppSettings())
    val settings = app.settings
    var baseUrl by remember(s.baseUrl) { mutableStateOf(s.baseUrl) }
    var baseUrlError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Pengaturan", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Tampilan", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "Sistem", "light" to "Terang", "dark" to "Gelap").forEach { (v, l) ->
                        FilterChip(l, selected = s.theme == v, onClick = { scope.launch { settings.setTheme(v) } })
                    }
                }

                Text("Baca", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                ToggleRow("Layar selalu menyala", s.alwaysAwake) { scope.launch { settings.setAlwaysAwake(it) } }
                if (s.alwaysAwake) {
                    Text("Batas waktu menyala", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AWAKE_OPTIONS.forEach { (m, l) ->
                            FilterChip(l, selected = s.awakeMinutes == m, onClick = { scope.launch { settings.setAwakeMinutes(m) } })
                        }
                    }
                }
                ToggleRow("Tap untuk turun ½ layar", s.tapToScroll) { scope.launch { settings.setTapToScroll(it) } }
                Text("Kecepatan autoscroll: ${s.autoScrollSpeed.toInt()} pt/dtk", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(value = s.autoScrollSpeed, onValueChange = { v -> scope.launch { settings.setAutoScrollSpeed(v) } }, valueRange = 15f..240f, steps = 44)
                ToggleRow("Lanjut chapter otomatis", s.autoNext) { scope.launch { settings.setAutoNext(it) } }
                if (s.autoNext) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Instan", 3 to "3 dtk", 5 to "5 dtk").forEach { (d, l) ->
                            FilterChip(l, selected = s.autoNextDelay == d, onClick = { scope.launch { settings.setAutoNextDelay(d) } })
                        }
                    }
                }
                ToggleRow("Kualitas gambar hemat (baca & unduh)", s.lowQuality) { scope.launch { settings.setLowQuality(it) } }

                Text("Sumber", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it; baseUrlError = null },
                    label = { Text("Base URL") },
                    singleLine = true,
                    isError = baseUrlError != null,
                    supportingText = baseUrlError?.let { { Text(it) } }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        val trimmed = baseUrl.trim()
                        if (!trimmed.startsWith("https://")) {
                            baseUrlError = "Harus diawali https://"
                        } else {
                            scope.launch { settings.setBaseUrl(trimmed); app.api.baseUrl = trimmed }
                        }
                    }) { Text("Simpan URL") }
                    TextButton(onClick = {
                        baseUrl = ApiClient.DEFAULT_BASE
                        scope.launch { settings.setBaseUrl(ApiClient.DEFAULT_BASE); app.api.baseUrl = ApiClient.DEFAULT_BASE }
                    }) { Text("Reset default") }
                }

                Text("Tentang", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text("Komik Box 1.0.1 · MIT License", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Selesai") } }
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
