package com.example.timer.ui

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.example.R
import com.example.timer.model.TimerFontId
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily

private val RobotoMonoFamily = FontFamily(
    Font(R.font.roboto_mono, FontWeight.Normal),
    Font(R.font.roboto_mono, FontWeight.Medium),
    Font(R.font.roboto_mono, FontWeight.SemiBold),
)

private val IbmPlexMonoFamily = FontFamily(
    Font(R.font.ibm_plex_mono, FontWeight.Normal),
    Font(R.font.ibm_plex_mono, FontWeight.Medium),
    Font(R.font.ibm_plex_mono, FontWeight.SemiBold),
)

private val SpaceGroteskFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold),
)

private val DmSansFamily = FontFamily(
    Font(R.font.dm_sans, FontWeight.Normal),
    Font(R.font.dm_sans, FontWeight.Medium),
    Font(R.font.dm_sans, FontWeight.SemiBold),
    Font(R.font.dm_sans, FontWeight.Bold),
)

fun resolveTimerFont(fontId: TimerFontId): FontFamily = when (fontId) {
    TimerFontId.JETBRAINS_MONO -> JetBrainsMonoFontFamily
    TimerFontId.ROBOTO_MONO -> RobotoMonoFamily
    TimerFontId.IBM_PLEX_MONO -> IbmPlexMonoFamily
    TimerFontId.INTER -> InterFontFamily
    TimerFontId.SPACE_GROTESK -> SpaceGroteskFamily
    TimerFontId.DM_SANS -> DmSansFamily
}

fun resolveFontWeight(weight: Int): FontWeight = when {
    weight <= 300 -> FontWeight.Light
    weight <= 400 -> FontWeight.Normal
    weight <= 500 -> FontWeight.Medium
    weight <= 600 -> FontWeight.SemiBold
    else -> FontWeight.Bold
}
