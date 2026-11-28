package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val KnopperDeepNavy = Color(0xFF061A48)
private val KnopperGoldAccent = Color(0xFFE5C87B)

@Composable
fun LaunchSplashOverlay(
    visible: Boolean,
    onAnimationFinished: () -> Unit
) {
    val imageAlpha = remember { Animatable(0f) }
    val imageScale = remember { Animatable(1.09f) }
    val sheenProgress = remember { Animatable(-0.4f) }
    val progressFill = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            launch {
                imageAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing)
                )
            }
            launch {
                imageScale.animateTo(
                    targetValue = 1.0f,
                    animationSpec = tween(durationMillis = 2000, easing = LinearOutSlowInEasing)
                )
            }
            launch {
                progressFill.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 2150, easing = FastOutSlowInEasing)
                )
            }
            launch {
                delay(520L)
                sheenProgress.animateTo(
                    targetValue = 1.4f,
                    animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing)
                )
            }
            delay(2250L)
            onAnimationFinished()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(
            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
        ) + scaleOut(
            targetScale = 1.05f,
            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(KnopperDeepNavy)
                .testTag("launch_splash_overlay")
        ) {
            val isLandscape = maxWidth > maxHeight
            val splashDrawableRes = if (isLandscape) {
                R.drawable.splash_knopper_landscape
            } else {
                R.drawable.splash_knopper_portrait
            }

            Image(
                painter = painterResource(id = splashDrawableRes),
                contentDescription = stringResource(R.string.cd_launch_splash),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = imageAlpha.value
                        scaleX = imageScale.value
                        scaleY = imageScale.value
                    }
                    .drawWithContent {
                        drawContent()
                        // Subtle metallic sheen sweeping diagonally across the brand artwork
                        val p = sheenProgress.value
                        if (p in -0.35f..1.35f) {
                            val startX = size.width * p
                            val bandWidth = size.width * 0.35f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.14f),
                                        KnopperGoldAccent.copy(alpha = 0.12f),
                                        Color.Transparent
                                    ),
                                    start = Offset(startX - bandWidth, 0f),
                                    end = Offset(startX + bandWidth, size.height)
                                )
                            )
                        }
                    }
            )

            // Minimalist bottom progress hairline keeping full focus on the brand artwork
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 48.dp, vertical = if (isLandscape) 20.dp else 36.dp)
                    .widthIn(max = 220.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFill.value.coerceIn(0f, 1f))
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF7CB7FF),
                                    KnopperGoldAccent
                                )
                            )
                        )
                )
            }
        }
    }
}
