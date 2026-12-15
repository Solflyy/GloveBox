package com.diolog.tracker.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diolog.tracker.R
import kotlinx.coroutines.delay

/**
 * Screen 1: Full-bleed coastal sunset splash matching the GloveBox visual showcase.
 */
@Composable
fun GloveBoxSplashScreen(
    onFinished: () -> Unit
) {
    var startProgress by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (startProgress) 0.72f else 0.15f,
        animationSpec = tween(durationMillis = 850),
        label = "splash_progress"
    )

    LaunchedEffect(Unit) {
        startProgress = true
        delay(1050)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GbBackground)
            .clickable(onClick = onFinished)
    ) {
        Image(
            painter = painterResource(R.drawable.home_coastal_sunset),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to GbBackground.copy(alpha = 0.72f),
                        0.38f to GbBackground.copy(alpha = 0.25f),
                        0.72f to GbBackground.copy(alpha = 0.55f),
                        1.0f to GbBackground.copy(alpha = 0.94f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 32.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(24.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFF7E5C2),
                                    GbPrimary,
                                    Color(0xFFE39B43)
                                ),
                                start = Offset(0f, 0f),
                                end = Offset(180f, 220f)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(R.drawable.gb_ic_brand_scooter),
                        contentDescription = "GloveBox",
                        tint = Color(0xFF141414),
                        modifier = Modifier.size(62.dp)
                    )
                }

                Spacer(Modifier.height(4.dp))

                Text(
                    text = "GloveBox",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.8).sp,
                    color = GbTextPrimary
                )

                Text(
                    text = "Your Vehicle.\nEverything in Its Place.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = GbTextPrimary.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center,
                    lineHeight = 23.sp
                )
            }

            // Bottom champagne progress indicator bar matching Screen 1 showcase
            Box(
                modifier = Modifier
                    .width(156.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.22f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(GbPrimary)
                )
            }
        }
    }
}

/**
 * Screen 2: Dark overlapping Honda Dio 110 onboarding showcase with 3 slides.
 */
@Composable
fun OnboardingWelcomeScreen(
    bikeName: String = "Honda Dio 110",
    onGetStarted: () -> Unit,
    onSkip: () -> Unit
) {
    var page by remember { mutableIntStateOf(0) }
    val titles = remember {
        listOf(
            "Track.\nMaintain.\nOrganise.",
            "Scan.\nCalculate.\nSave.",
            "Dickey Vault\nAlways\nWith You."
        )
    }
    val subtitles = remember(bikeName) {
        listOf(
            "Fuel, service, documents\nand complete care for\nyour $bikeName.",
            "Offline odometer, UPI\nreceipt scanning & real\nfull-tank mileage.",
            "Smart-crop RC, PUC &\ninsurance alerts right\nwhen you need them."
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GbBackground)
    ) {
        // Warm studio ambient behind overlapping scooter on the right
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GbPrimary.copy(alpha = 0.14f),
                        GbAccentOrange.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.78f, size.height * 0.42f),
                    radius = size.width * 0.75f
                )
            )
        }

        // Overlapping front-3/4 cutout from right edge matching Screen 2
        Image(
            painter = painterResource(R.drawable.vehicle_dio_default),
            contentDescription = bikeName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 84.dp, y = (-26).dp)
                .width(340.dp)
                .height(410.dp)
        )

        // Subtle left-to-right scrim so bold white headline stays crisp over any edge
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to GbBackground.copy(alpha = 0.92f),
                        0.48f to GbBackground.copy(alpha = 0.65f),
                        1.0f to Color.Transparent
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onSkip) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.titleMedium,
                        color = GbTextSecondary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .padding(top = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text(
                    text = titles[page],
                    fontSize = 40.sp,
                    lineHeight = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1.2).sp,
                    color = GbTextPrimary
                )
                Text(
                    text = subtitles[page],
                    style = MaterialTheme.typography.bodyLarge,
                    color = GbTextPrimary.copy(alpha = 0.85f),
                    lineHeight = 23.sp
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(3) { idx ->
                        val active = idx == page
                        Box(
                            modifier = Modifier
                                .size(if (active) 9.dp else 7.dp)
                                .clip(CircleShape)
                                .background(if (active) GbTextPrimary else Color.White.copy(alpha = 0.28f))
                                .clickable { page = idx }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(GbPrimary)
                        .clickable {
                            if (page < 2) page += 1 else onGetStarted()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(R.drawable.ic_arrow_forward),
                        contentDescription = "Continue",
                        tint = GbOnPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ScooterHeroGraphic(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    DioColors.Champagne.copy(alpha = 0.22f),
                    DioColors.BurntOrange.copy(alpha = 0.06f),
                    Color.Transparent
                ),
                center = Offset(w * 0.55f, h * 0.52f),
                radius = w * 0.44f
            ),
            radius = w * 0.44f,
            center = Offset(w * 0.55f, h * 0.52f)
        )

        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, DioColors.Champagne.copy(alpha = 0.35f), Color.Transparent)
            ),
            start = Offset(w * 0.08f, h * 0.85f),
            end = Offset(w * 0.92f, h * 0.85f),
            strokeWidth = 2.5f,
            cap = StrokeCap.Round
        )

        val rearWheel = Offset(w * 0.29f, h * 0.73f)
        val frontWheel = Offset(w * 0.72f, h * 0.73f)
        val wheelR = h * 0.12f

        listOf(rearWheel, frontWheel).forEach { center ->
            drawCircle(color = Color(0xFF1C1C20), radius = wheelR, center = center)
            drawCircle(
                color = DioColors.BurntOrange,
                radius = wheelR * 0.55f,
                center = center,
                style = Stroke(width = 4.5f)
            )
            drawCircle(color = DioColors.Champagne, radius = wheelR * 0.16f, center = center)
        }

        val bodyPath = Path().apply {
            moveTo(w * 0.19f, h * 0.56f)
            quadraticTo(w * 0.25f, h * 0.43f, w * 0.42f, h * 0.47f)
            lineTo(w * 0.48f, h * 0.66f)
            lineTo(w * 0.62f, h * 0.66f)
            lineTo(w * 0.68f, h * 0.36f)
            quadraticTo(w * 0.76f, h * 0.43f, w * 0.76f, h * 0.59f)
            lineTo(w * 0.64f, h * 0.70f)
            lineTo(w * 0.34f, h * 0.70f)
            close()
        }
        drawPath(
            path = bodyPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF2B2B30), Color(0xFFF3ECE1)),
                start = Offset(w * 0.2f, h * 0.55f),
                end = Offset(w * 0.78f, h * 0.42f)
            )
        )

        drawRoundRect(
            color = Color(0xFF18181B),
            topLeft = Offset(w * 0.23f, h * 0.42f),
            size = Size(w * 0.22f, h * 0.065f),
            cornerRadius = CornerRadius(24f, 24f)
        )

        drawLine(
            color = DioColors.Champagne,
            start = Offset(w * 0.67f, h * 0.37f),
            end = Offset(w * 0.64f, h * 0.25f),
            strokeWidth = 8f,
            cap = StrokeCap.Round
        )
        drawRoundRect(
            color = Color(0xFF222227),
            topLeft = Offset(w * 0.60f, h * 0.21f),
            size = Size(w * 0.12f, h * 0.06f),
            cornerRadius = CornerRadius(14f, 14f)
        )

        val beamPath = Path().apply {
            moveTo(w * 0.75f, h * 0.44f)
            lineTo(w * 0.96f, h * 0.36f)
            lineTo(w * 0.96f, h * 0.56f)
            close()
        }
        drawPath(
            path = beamPath,
            brush = Brush.horizontalGradient(
                colors = listOf(DioColors.Champagne.copy(alpha = 0.45f), Color.Transparent),
                startX = w * 0.75f,
                endX = w * 0.96f
            )
        )
        drawCircle(
            color = Color(0xFFFFF8EC),
            radius = 7f,
            center = Offset(w * 0.75f, h * 0.45f)
        )
    }
}
