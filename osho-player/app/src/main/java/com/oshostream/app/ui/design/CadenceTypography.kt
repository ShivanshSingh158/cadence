package com.oshostream.app.ui.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.oshostream.app.R

val CadenceInterfaceFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

val CadenceDisplayFamily = FontFamily(
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold)
)

/**
 * Fixed Cadence Quiet Premium typography hierarchy (zero negative letter spacing).
 */
@Immutable
data class CadenceTypeScale(
    val display: TextStyle = TextStyle(
        color = CadencePalette.Neutral50,
        fontFamily = CadenceDisplayFamily,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp
    ),
    val pageTitle: TextStyle = TextStyle(
        color = CadencePalette.Neutral50,
        fontFamily = CadenceInterfaceFamily,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp
    ),
    val sectionTitle: TextStyle = TextStyle(
        color = CadencePalette.Neutral50,
        fontFamily = CadenceInterfaceFamily,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp
    ),
    val mediaTitle: TextStyle = TextStyle(
        color = CadencePalette.Neutral50,
        fontFamily = CadenceInterfaceFamily,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp
    ),
    val body: TextStyle = TextStyle(
        color = CadencePalette.Neutral50,
        fontFamily = CadenceInterfaceFamily,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp
    ),
    val metadata: TextStyle = TextStyle(
        color = CadencePalette.Neutral200,
        fontFamily = CadenceInterfaceFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp
    ),
    val microLabel: TextStyle = TextStyle(
        color = CadencePalette.BlueAccent,
        fontFamily = CadenceInterfaceFamily,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp
    ),
    val numeric: TextStyle = TextStyle(
        color = CadencePalette.Neutral200,
        fontFamily = CadenceInterfaceFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    val buttonLabel: TextStyle = TextStyle(
        color = CadencePalette.Neutral50,
        fontFamily = CadenceInterfaceFamily,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp
    ),
    val chipLabel: TextStyle = TextStyle(
        color = CadencePalette.Neutral50,
        fontFamily = CadenceInterfaceFamily,
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp
    )
)

val DefaultCadenceTypography = CadenceTypeScale()

val LocalCadenceTypography = staticCompositionLocalOf { DefaultCadenceTypography }
