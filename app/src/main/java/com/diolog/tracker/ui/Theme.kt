package com.diolog.tracker.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Exact tokens from GloveBox_Android_Design_Asset_Kit_v1/android-compose/Color.kt
val GbBackground = Color(0xFF080B0C)
val GbSurface = Color(0xFF151517)
val GbSurfaceElevated = Color(0xFF232326)
val GbSurfaceVariant = Color(0xFF2E2F33)
val GbOutline = Color(0xFF3A3B3F)
val GbPrimary = Color(0xFFEBD2AA)
val GbOnPrimary = Color(0xFF171717)
val GbTextPrimary = Color(0xFFF5F0E8)
val GbTextSecondary = Color(0xFFA8A19A)
val GbAccentOrange = Color(0xFFF47732)
val GbSuccess = Color(0xFF22C55E)
val GbWarning = Color(0xFFF5B942)
val GbError = Color(0xFFEF4444)

object DioColors {
    val ObsidianBg = GbBackground
    val CardSurface = GbSurface
    val CardElevated = GbSurfaceElevated
    val CardBorder = GbOutline
    val Champagne = GbPrimary
    val BurntOrange = GbAccentOrange
    val DarkOnChampagne = GbOnPrimary
    val TextPrimary = GbTextPrimary
    val TextSecondary = GbTextSecondary
    val TextMuted = Color(0xFF7B7670)
    val SuccessGreen = GbSuccess
    val SuccessBg = Color(0xFF0F2E22)
    val WarningAmber = GbWarning
    val WarningBg = Color(0xFF2E210F)
    val DangerRed = GbError
    val DangerBg = Color(0xFF331416)
}

private val GloveBoxDarkColorScheme = darkColorScheme(
    primary = GbPrimary,
    onPrimary = GbOnPrimary,
    primaryContainer = GbSurfaceElevated,
    onPrimaryContainer = GbPrimary,
    secondary = GbPrimary,
    onSecondary = GbOnPrimary,
    secondaryContainer = GbSurfaceElevated,
    onSecondaryContainer = GbTextPrimary,
    tertiary = GbWarning,
    tertiaryContainer = Color(0xFF2E210F),
    onTertiaryContainer = Color(0xFFFDE68A),
    background = GbBackground,
    onBackground = GbTextPrimary,
    surface = GbSurface,
    onSurface = GbTextPrimary,
    surfaceVariant = GbSurfaceVariant,
    onSurfaceVariant = GbTextSecondary,
    outline = GbOutline,
    outlineVariant = GbOutline,
    error = GbError
)

private val GloveBoxTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-1.1).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.5.sp,
        lineHeight = 16.sp
    )
)

val NumericMonoLarge = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.SemiBold,
    fontSize = 24.sp,
    lineHeight = 30.sp,
    fontFeatureSettings = "tnum"
)

val NumericMonoMedium = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.SemiBold,
    fontSize = 18.sp,
    lineHeight = 24.sp,
    fontFeatureSettings = "tnum"
)

val NumericMonoSmall = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Medium,
    fontSize = 13.sp,
    lineHeight = 18.sp,
    fontFeatureSettings = "tnum"
)

private val GloveBoxShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun DioLogTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GloveBoxDarkColorScheme,
        typography = GloveBoxTypography,
        shapes = GloveBoxShapes,
        content = content
    )
}

/**
 * Exact card component from GloveBox_Android_Design_Asset_Kit_v1/android-compose/GloveBoxCard.kt
 */
@Composable
fun GloveBoxCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF19191D), Color(0xFF121315))
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .border(0.85.dp, GbOutline.copy(alpha = 0.52f), RoundedCornerShape(24.dp))
            .padding(18.dp),
        content = content
    )
}

@Composable
fun GbPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconRes: Int? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp)
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = GbPrimary,
            contentColor = GbOnPrimary
        ),
        contentPadding = contentPadding,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        if (iconRes != null) {
            Icon(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GbSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconRes: Int? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp)
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = GbSurface,
            contentColor = GbTextPrimary
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, GbOutline),
        contentPadding = contentPadding,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        if (iconRes != null) {
            Icon(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GbStatusChip(
    text: String,
    fgColor: Color,
    bgColor: Color,
    iconRes: Int? = null
) {
    Row(
        modifier = Modifier
            .heightIn(min = 28.dp)
            .background(bgColor, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
            Icon(
                painterResource(iconRes),
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = fgColor
        )
    }
}

@Composable
fun AtmosphericHeroBackdrop(
    imageRes: Int,
    modifier: Modifier = Modifier,
    height: Dp = 240.dp
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        Image(
            painter = painterResource(imageRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.22f),
                        0.62f to GbBackground.copy(alpha = 0.78f),
                        1f to GbBackground
                    )
                )
        )
    }
}

/**
 * Shared dark top bar matching the <- Title layout across sub-screens in the 10-screen showcase.
 */
@Composable
fun GbScreenTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = GbTextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        } else {
            Spacer(Modifier.size(48.dp))
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = GbTextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
        )

        Box(
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            trailing()
        }
    }
}
