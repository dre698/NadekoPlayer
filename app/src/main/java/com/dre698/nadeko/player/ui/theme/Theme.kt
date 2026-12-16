package com.dre698.nadeko.player.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dre698.nadeko.player.nadeko
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec

private val FallbackSeed = Color(0xFFB4637A)

internal val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(40.dp),
)

internal fun specOf(name: String): ColorSpec.SpecVersion =
    ColorSpec.SpecVersion.entries.firstOrNull { it.name == name } ?: ColorSpec.SpecVersion.SPEC_2025

/** Color scheme generated with Material Color Utilities; the spec version is user-selectable. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NadekoTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val settings = context.nadeko.settings
    val dark = isSystemInDarkTheme()
    val dynamic by settings.dynamicColor.flow.collectAsStateWithLifecycle()
    val specName by settings.colorSpec.flow.collectAsStateWithLifecycle()

    val seed = if (dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Color(context.getColor(android.R.color.system_accent1_500))
    } else {
        FallbackSeed
    }
    val spec = specOf(specName)
    val scheme = remember(seed, dark, spec) {
        dynamicColorScheme(
            seedColor = seed,
            isDark = dark,
            style = PaletteStyle.TonalSpot,
            specVersion = spec,
        )
    }
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = MotionScheme.expressive(),
        shapes = ExpressiveShapes,
        typography = Typography(),
        content = content,
    )
}
