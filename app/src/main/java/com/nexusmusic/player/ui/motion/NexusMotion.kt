package com.nexusmusic.player.ui.motion

import android.animation.ValueAnimator

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay

/**
 * NEXUS Music — SONIC NOIR motion configuration.
 *
 * Keep motion expressive but restrained. Motion can be disabled from
 * Appearance settings, while intensity adjusts the overall timing and
 * travel distance. Android's system animator setting is respected too.
 */
data class NexusMotionSettings(
    val enabled: Boolean = true,
    val intensity: Float = 1f
) {
    val normalizedIntensity: Float
        get() = intensity.coerceIn(0.5f, 1.5f)
}

private val LocalNexusMotionSettings = staticCompositionLocalOf {
    NexusMotionSettings()
}

/**
 * Place once around the app's content. Pass the user's saved Appearance
 * settings here so every screen uses the same motion policy.
 */
@Composable
fun NexusMotionProvider(
    settings: NexusMotionSettings = NexusMotionSettings(),
    content: @Composable () -> Unit
) {
    val systemAnimationsEnabled = remember {
        runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
    }

    val effectiveSettings = remember(settings, systemAnimationsEnabled) {
        settings.copy(
            enabled = settings.enabled && systemAnimationsEnabled
        )
    }

    CompositionLocalProvider(
        LocalNexusMotionSettings provides effectiveSettings,
        content = content
    )
}

@Composable
fun rememberNexusMotionSettings(): NexusMotionSettings =
    LocalNexusMotionSettings.current

/**
 * Staggered fade / lift / scale entrance for screen sections and list rows.
 * The delayed state is reset correctly when the key or motion setting changes.
 */
@Composable
fun NexusReveal(
    visible: Boolean,
    modifier: Modifier = Modifier,
    delayMillis: Int = 0,
    distanceFraction: Float = 0.035f,
    content: @Composable androidx.compose.animation.AnimatedVisibilityScope.() -> Unit
) {
    val settings = rememberNexusMotionSettings()
    var delayedVisible by androidx.compose.runtime.remember(visible, delayMillis, settings) {
        androidx.compose.runtime.mutableStateOf(
            visible && !settings.enabled
        )
    }

    LaunchedEffect(visible, delayMillis, settings) {
        if (!visible) {
            delayedVisible = false
        } else if (!settings.enabled) {
            delayedVisible = true
        } else {
            delayedVisible = false
            if (delayMillis > 0) delay(delayMillis.toLong())
            delayedVisible = true
        }
    }

    val duration = (420f * settings.normalizedIntensity)
        .toInt()
        .coerceIn(180, 900)
    val travel = distanceFraction.coerceIn(0f, 0.12f) *
            settings.normalizedIntensity

    AnimatedVisibility(
        visible = delayedVisible,
        modifier = modifier,
        enter = if (settings.enabled) {
            fadeIn(
                animationSpec = tween(
                    durationMillis = duration,
                    easing = FastOutSlowInEasing
                )
            ) + slideInVertically(
                initialOffsetY = { fullHeight ->
                    (fullHeight * travel).toInt()
                },
                animationSpec = tween(
                    durationMillis = duration,
                    easing = FastOutSlowInEasing
                )
            ) + scaleIn(
                initialScale = 0.985f,
                animationSpec = tween(
                    durationMillis = duration,
                    easing = FastOutSlowInEasing
                )
            )
        } else {
            EnterTransition.None
        },
        exit = if (settings.enabled) {
            fadeOut(
                animationSpec = tween(durationMillis = 150)
            ) + slideOutVertically(
                targetOffsetY = { fullHeight ->
                    (fullHeight * travel * 0.45f).toInt()
                },
                animationSpec = tween(durationMillis = 150)
            ) + scaleOut(
                targetScale = 0.99f,
                animationSpec = tween(durationMillis = 150)
            )
        } else {
            ExitTransition.None
        },
        content = content
    )
}

/**
 * Animated content replacement for tabs, track metadata, and compact player
 * state. Uses a short fade with a tiny directional lift instead of a large
 * page-slide that can make a music app feel slow.
 */
@Composable
fun <T> NexusAnimatedContent(
    targetState: T,
    modifier: Modifier = Modifier,
    label: String = "NEXUS content transition",
    content: @Composable AnimatedContentScope.(T) -> Unit
) {
    val settings = rememberNexusMotionSettings()
    val duration = (280f * settings.normalizedIntensity)
        .toInt()
        .coerceIn(140, 600)

    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = {
            if (!settings.enabled) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                (
                        fadeIn(tween(duration, easing = FastOutSlowInEasing)) +
                                scaleIn(
                                    initialScale = 0.985f,
                                    animationSpec = tween(duration, easing = FastOutSlowInEasing)
                                ) +
                                slideInVertically(
                                    initialOffsetY = { height -> (height * 0.025f).toInt() },
                                    animationSpec = tween(duration, easing = FastOutSlowInEasing)
                                )
                        ) togetherWith (
                        fadeOut(tween((duration * 0.65f).toInt().coerceAtLeast(90))) +
                                scaleOut(
                                    targetScale = 0.992f,
                                    animationSpec = tween((duration * 0.65f).toInt().coerceAtLeast(90))
                                )
                        )
            }
        },
        label = label,
        content = content
    )
}

/**
 * Click feedback for cards and icon buttons. Use instead of adding a second
 * clickable to the same component: this modifier owns the click interaction.
 */
@Composable
fun Modifier.nexusClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.975f,
    onClick: () -> Unit
): Modifier {
    val settings = rememberNexusMotionSettings()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val targetScale = if (enabled && settings.enabled && isPressed) {
        pressedScale.coerceIn(0.90f, 1f)
    } else {
        1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "NEXUS press feedback"
    )
    val indication = LocalIndication.current

    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .indication(interactionSource, indication)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}