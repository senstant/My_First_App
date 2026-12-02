package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashIntroOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ringSweep = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.62f) }
    val logoAlpha = remember { Animatable(0f) }
    val wordmarkAlpha = remember { Animatable(0f) }
    val wordmarkSpacing = remember { Animatable(2f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val glowPulse = remember { Animatable(0.25f) }

    LaunchedEffect(visible) {
        if (visible) {
            ringSweep.snapTo(0f)
            logoScale.snapTo(0.62f)
            logoAlpha.snapTo(0f)
            wordmarkAlpha.snapTo(0f)
            wordmarkSpacing.snapTo(2f)
            subtitleAlpha.snapTo(0f)
            glowPulse.snapTo(0.25f)

            launch {
                logoAlpha.animateTo(1f, animationSpec = tween(450, easing = FastOutSlowInEasing))
            }
            launch {
                logoScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                )
            }
            launch {
                ringSweep.animateTo(
                    targetValue = 360f,
                    animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
                )
            }
            launch {
                glowPulse.animateTo(
                    targetValue = 0.85f,
                    animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing)
                )
            }
            delay(320L)
            launch {
                wordmarkAlpha.animateTo(1f, animationSpec = tween(550, easing = FastOutSlowInEasing))
            }
            launch {
                wordmarkSpacing.animateTo(9.5f, animationSpec = tween(850, easing = FastOutSlowInEasing))
            }
            delay(300L)
            subtitleAlpha.animateTo(1f, animationSpec = tween(480, easing = FastOutSlowInEasing))
            delay(650L)
            onFinished()
        }
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(480, easing = FastOutSlowInEasing)) +
            slideOutVertically(
                targetOffsetY = { -it / 10 },
                animationSpec = tween(480, easing = FastOutSlowInEasing)
            ),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF15100D)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f - 48f)
                val glowRadius = size.minDimension * 0.58f * glowPulse.value
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x3BE6C79C),
                            Color(0x14B88B4A),
                            Color.Transparent
                        ),
                        center = center,
                        radius = glowRadius.coerceAtLeast(1f)
                    ),
                    radius = glowRadius,
                    center = center
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(24.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(144.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 3.dp.toPx()
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        val topLeft = Offset(strokePx / 2f, strokePx / 2f)

                        drawArc(
                            color = Color(0x2AE6C79C),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = 1.dp.toPx())
                        )

                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color(0xFF9C6644),
                                    Color(0xFFE6C79C),
                                    Color(0xFFFAF7F2),
                                    Color(0xFFE6C79C)
                                )
                            ),
                            startAngle = -90f,
                            sweepAngle = ringSweep.value,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }

                    Image(
                        painter = painterResource(id = R.drawable.veloura_app_icon),
                        contentDescription = stringResource(R.string.brand_wordmark),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(110.dp)
                            .scale(logoScale.value)
                            .alpha(logoAlpha.value)
                            .clip(CircleShape)
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                Text(
                    text = stringResource(R.string.brand_wordmark),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 34.sp,
                        letterSpacing = wordmarkSpacing.value.sp
                    ),
                    color = Color(0xFFFAF7F2),
                    modifier = Modifier.alpha(wordmarkAlpha.value)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.brand_subtitle),
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 2.4.sp
                    ),
                    color = Color(0xFFE6C79C),
                    modifier = Modifier.alpha(subtitleAlpha.value)
                )
            }
        }
    }
}
