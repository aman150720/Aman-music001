package com.aman.music.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.os.SystemClock
import androidx.media3.common.Player
import com.aman.music.playback.SleepTimer
import kotlinx.coroutines.delay
import com.aman.music.PlaybackViewModel
import com.aman.music.ui.theme.*

fun fmt(ms: Long) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

@Composable
fun NowPlayingScreen(vm: PlaybackViewModel, onBack: () -> Unit, onQueue: () -> Unit) {
    val ui by vm.state.collectAsState()
    val favorite by vm.favorite.collectAsState()
    var drag by remember { mutableStateOf<Float?>(null) }
    val dur = ui.durationMs.coerceAtLeast(1)
    val reduce = LocalReduceMotion.current
    // Artwork gently "breathes" down when paused, back up when playing.
    val scale by animateFloatAsState(if (ui.isPlaying || reduce) 1f else .9f, motion(spring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)), label = "artScale")
    val dim = Muted
    val sleep by SleepTimer.active.collectAsState()
    var showSleep by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(sleep) { while (sleep != null) { now = SystemClock.elapsedRealtime(); delay(1000) } }   // ticks only while a timer runs and this screen is visible

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(PurpleDeep.copy(alpha = .30f), Amoled)))) {
        if (showSleep) SleepTimerDialog { showSleep = false }
        Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onBack) { Icon(Icons.Filled.KeyboardArrowDown, "Close", Modifier.size(32.dp)) }
                Text("Now playing", Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                sleep?.let { Text(fmt((it.endAtMs - now).coerceAtLeast(0)), style = MaterialTheme.typography.labelMedium, color = Purple) }
                IconButton({ showSleep = true }) { Icon(Icons.Filled.Timer, if (sleep != null) "Sleep timer running" else "Sleep timer", tint = if (sleep != null) Purple else MaterialTheme.colorScheme.onBackground) }
                IconButton(onQueue) { Icon(Icons.Filled.QueueMusic, "Queue") }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth(), Alignment.Center) {
                Artwork(
                    ui.uri?.toString(), ART_FULL,
                    Modifier.widthIn(max = 380.dp).fillMaxWidth().aspectRatio(1f).graphicsLayer { scaleX = scale; scaleY = scale },
                    RoundedCornerShape(28.dp), 96.dp, fade = true
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(ui.title.ifEmpty { "Nothing playing" }, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(ui.artist, style = MaterialTheme.typography.titleMedium, color = Purple, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(ui.album, style = MaterialTheme.typography.bodyMedium, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(12.dp))
            Slider(
                value = drag ?: (ui.positionMs.toFloat() / dur).coerceIn(0f, 1f),
                onValueChange = { drag = it },
                onValueChangeFinished = { drag?.let { vm.seekTo((it * dur).toLong()) }; drag = null },
                enabled = ui.hasMedia,
                colors = SliderDefaults.colors(thumbColor = Purple, activeTrackColor = Purple, inactiveTrackColor = Color(0xFF2A2236))
            )
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(fmt(drag?.let { (it * dur).toLong() } ?: ui.positionMs), style = MaterialTheme.typography.labelMedium, color = dim)
                Text(fmt(ui.durationMs), style = MaterialTheme.typography.labelMedium, color = dim)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                PlayerButton(Icons.Filled.Shuffle, if (ui.shuffle) "Shuffle on" else "Shuffle off", vm::toggleShuffle, tint = if (ui.shuffle) Purple else dim)
                PlayerButton(Icons.Filled.SkipPrevious, "Previous", vm::previous, iconSize = 38.dp)
                PlayerButton(
                    if (ui.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (ui.isPlaying) "Pause" else "Play",
                    vm::togglePlay, size = 76.dp, iconSize = 42.dp, filled = true
                )
                PlayerButton(Icons.Filled.SkipNext, "Next", vm::next, iconSize = 38.dp)
                PlayerButton(
                    if (ui.repeat == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    when (ui.repeat) { Player.REPEAT_MODE_ONE -> "Repeat one"; Player.REPEAT_MODE_ALL -> "Repeat all"; else -> "Repeat off" },
                    vm::cycleRepeat, tint = if (ui.repeat != Player.REPEAT_MODE_OFF) Purple else dim
                )
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                PlayerButton(Icons.Filled.Replay10, "Back 10 seconds", vm::back10, tint = dim)
                FavoriteHeart(favorite, vm::toggleFavorite, size = 28.dp)
                PlayerButton(Icons.Filled.Forward10, "Forward 10 seconds", vm::forward10, tint = dim)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
