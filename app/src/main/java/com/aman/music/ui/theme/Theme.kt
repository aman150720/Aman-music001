package com.aman.music.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Purple = Color(0xFFB47CFF)
val PurpleDeep = Color(0xFF7B3FE4)
val Amoled = Color(0xFF000000)
val Surface1 = Color(0xFF0E0B14)
val Surface2 = Color(0xFF181222)
val Muted = Color(0xFF9E96AD)

private val scheme = darkColorScheme(
    primary = Purple, onPrimary = Color.Black, secondary = PurpleDeep, tertiary = Color(0xFFD7B8FF),
    background = Amoled, onBackground = Color(0xFFEDE7F6),
    surface = Surface1, onSurface = Color(0xFFEDE7F6),
    surfaceVariant = Surface2, onSurfaceVariant = Muted,
    outline = Color(0xFF3A3147), primaryContainer = Color(0xFF2A1B4D), onPrimaryContainer = Color(0xFFE9DDFF)
)

private val base = Typography()
private val typo = base.copy(
    headlineLarge = base.headlineLarge.copy(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    titleLarge = base.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(fontWeight = FontWeight.Medium),
    labelMedium = base.labelMedium.copy(letterSpacing = 0.2.sp)
)
private val shapes = Shapes(small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp))

/** True when the user turned system animations off; every animation in the app then snaps instead. */
val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
fun <T> motion(spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> = if (LocalReduceMotion.current) snap() else spec

@Composable
fun AmanTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val reduce = remember {
        runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
    CompositionLocalProvider(LocalReduceMotion provides reduce) {
        MaterialTheme(colorScheme = scheme, typography = typo, shapes = shapes, content = content)
    }
}
