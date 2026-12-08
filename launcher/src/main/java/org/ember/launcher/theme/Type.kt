package org.ember.launcher.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.ember.launcher.R

// Variable fonts: each weight picks its point on the font's weight axis.
val SpaceGrotesk = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Light),
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
)

val Inter = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
)

/** The type scale from design/tokens.json. */
object EmberType {
    val clockHome = TextStyle(
        fontFamily = SpaceGrotesk, fontWeight = FontWeight.Light,
        fontSize = 56.sp, lineHeight = 58.sp, letterSpacing = (-0.04).em, color = EmberDark.text,
    )
    val title = TextStyle(
        fontFamily = SpaceGrotesk, fontWeight = FontWeight.Medium,
        fontSize = 28.sp, letterSpacing = (-0.02).em, color = EmberDark.text,
    )
    val pinned = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.Medium,
        fontSize = 26.sp, letterSpacing = (-0.01).em, color = EmberDark.text,
    )
    val appList = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.Medium,
        fontSize = 20.sp, color = EmberDark.text,
    )
    val body = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 22.sp, color = EmberDark.text,
    )
    val quiet = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, color = EmberDark.textQuiet,
    )
    val small = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, color = EmberDark.textQuiet,
    )
    val label = TextStyle(
        fontFamily = SpaceGrotesk, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, letterSpacing = 0.14.em, color = EmberDark.textQuiet,
    )
}
