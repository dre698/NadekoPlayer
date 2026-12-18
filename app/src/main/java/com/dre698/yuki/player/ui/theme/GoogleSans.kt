package com.dre698.yuki.player.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.dre698.yuki.player.R

/** Google Sans Flex with its rounded axis fully on, which reads as Google Sans Rounded. */
private const val ROUNDNESS = 100f

@OptIn(ExperimentalTextApi::class)
private fun flex(weight: FontWeight) = Font(
    resId = R.font.gflex_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.Setting("ROND", ROUNDNESS),
    ),
)

val GoogleSansRounded = FontFamily(
    flex(FontWeight.Light),
    flex(FontWeight.Normal),
    flex(FontWeight.Medium),
    flex(FontWeight.SemiBold),
    flex(FontWeight.Bold),
)

/** [base] with every style set in [GoogleSansRounded]. */
fun roundedTypography(base: Typography): Typography {
    fun TextStyle.rounded() = copy(fontFamily = GoogleSansRounded)
    return base.copy(
        displayLarge = base.displayLarge.rounded(),
        displayMedium = base.displayMedium.rounded(),
        displaySmall = base.displaySmall.rounded(),
        headlineLarge = base.headlineLarge.rounded(),
        headlineMedium = base.headlineMedium.rounded(),
        headlineSmall = base.headlineSmall.rounded(),
        titleLarge = base.titleLarge.rounded(),
        titleMedium = base.titleMedium.rounded(),
        titleSmall = base.titleSmall.rounded(),
        bodyLarge = base.bodyLarge.rounded(),
        bodyMedium = base.bodyMedium.rounded(),
        bodySmall = base.bodySmall.rounded(),
        labelLarge = base.labelLarge.rounded(),
        labelMedium = base.labelMedium.rounded(),
        labelSmall = base.labelSmall.rounded(),
    )
}
