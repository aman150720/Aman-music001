package com.aman.music.playback

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow

/** Holds the active sleep timer. The countdown itself runs inside PlaybackService so it keeps working with the screen off. */
object SleepTimer {
    /** [endAtMs] uses SystemClock.elapsedRealtime(), so changing the phone clock does not affect it. */
    data class Spec(val endAtMs: Long, val fade: Boolean)
    val active = MutableStateFlow<Spec?>(null)
    fun start(minutes: Int, fade: Boolean) { active.value = Spec(SystemClock.elapsedRealtime() + minutes.coerceIn(1, 1440) * 60_000L, fade) }
    fun cancel() { active.value = null }
    fun finish(spec: Spec) { active.compareAndSet(spec, null) }
}
