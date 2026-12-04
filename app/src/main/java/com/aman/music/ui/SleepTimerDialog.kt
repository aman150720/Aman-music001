package com.aman.music.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aman.music.playback.SleepTimer
import com.aman.music.ui.theme.Muted
import com.aman.music.ui.theme.Purple
import kotlinx.coroutines.delay

/** The countdown itself runs in PlaybackService (works with the screen off); this dialog only starts, cancels and displays it. */
@Composable
fun SleepTimerDialog(onDismiss: () -> Unit) {
    val spec by SleepTimer.active.collectAsState()
    var fade by remember { mutableStateOf(true) }
    var custom by remember { mutableStateOf("") }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(spec) { while (spec != null) { now = SystemClock.elapsedRealtime(); delay(1000) } }   // ticks only while this dialog is open
    val customMin = custom.toIntOrNull()?.takeIf { it in 1..1440 }

    AlertDialog(
        onDismissRequest = onDismiss, title = { Text("Sleep timer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                spec?.let { s ->
                    Text("Pausing in ${fmt((s.endAtMs - now).coerceAtLeast(0))}", color = Purple, style = MaterialTheme.typography.titleMedium)
                    OutlinedButton({ SleepTimer.cancel() }) { Text("Cancel timer") }
                }
                Text(if (spec == null) "Pause playback after:" else "Change to:", color = Muted)
                listOf(listOf(5, 10, 15), listOf(30, 45, 60)).forEach { rowMin ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowMin.forEach { m -> OutlinedButton({ SleepTimer.start(m, fade); onDismiss() }, Modifier.weight(1f)) { Text("$m min") } }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        custom, { custom = it.filter(Char::isDigit).take(4) }, Modifier.weight(1f), singleLine = true,
                        label = { Text("Custom minutes") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    Button({ customMin?.let { SleepTimer.start(it, fade); onDismiss() } }, enabled = customMin != null) { Text("Set") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Fade volume out at the end", Modifier.weight(1f))
                    Switch(fade, { fade = it })
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Close") } }
    )
}
