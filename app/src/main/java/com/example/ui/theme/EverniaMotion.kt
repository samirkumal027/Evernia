package com.example.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.delay

/**
 * Shared spring & screen-transition primitives for EVERNIA WORLD.
 * Automatically relaxes motion when the user enables Reduced Motion in Settings.
 */
object EverniaMotion {
    const val FAST_MS = 180
    const val STANDARD_MS = 260

    fun <T> bouncySpring() = spring<T>(
        dampingRatio = 0.62f,
        stiffness = Spring.StiffnessMedium,
    )

    fun <T> crispSpring() = spring<T>(
        dampingRatio = 0.80f,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun screenOpenTransform(forward: Boolean = true, reducedMotion: Boolean = false): ContentTransform {
        if (reducedMotion) {
            return fadeIn(tween(110)) togetherWith fadeOut(tween(90))
        }
        val sign = if (forward) 1 else -1
        return (
            slideInHorizontally(
                animationSpec = tween(STANDARD_MS, easing = FastOutSlowInEasing),
                initialOffsetX = { fullWidth -> sign * (fullWidth / 5) },
            ) + fadeIn(tween(STANDARD_MS - 30)) + scaleIn(
                initialScale = 0.965f,
                animationSpec = tween(STANDARD_MS, easing = FastOutSlowInEasing),
            )
            ) togetherWith (
            slideOutHorizontally(
                animationSpec = tween(FAST_MS + 40, easing = FastOutSlowInEasing),
                targetOffsetX = { fullWidth -> -sign * (fullWidth / 7) },
            ) + fadeOut(tween(FAST_MS)) + scaleOut(
                targetScale = 0.975f,
                animationSpec = tween(FAST_MS + 30),
            )
            )
    }

    fun overlayTransition(enteringOverlay: Boolean, reducedMotion: Boolean = false): ContentTransform {
        if (reducedMotion) {
            return fadeIn(tween(110)) togetherWith fadeOut(tween(90))
        }
        return if (enteringOverlay) {
            (
                slideInHorizontally(
                    animationSpec = tween(STANDARD_MS + 20, easing = FastOutSlowInEasing),
                    initialOffsetX = { fullWidth -> fullWidth / 4 },
                ) + fadeIn(tween(STANDARD_MS - 20)) + scaleIn(
                    initialScale = 0.96f,
                    animationSpec = tween(STANDARD_MS + 20, easing = FastOutSlowInEasing),
                )
                ) togetherWith (
                slideOutHorizontally(
                    animationSpec = tween(FAST_MS + 50, easing = FastOutSlowInEasing),
                    targetOffsetX = { fullWidth -> -fullWidth / 8 },
                ) + fadeOut(tween(FAST_MS)) + scaleOut(
                    targetScale = 0.96f,
                    animationSpec = tween(FAST_MS + 40),
                )
                )
        } else {
            (
                slideInHorizontally(
                    animationSpec = tween(STANDARD_MS, easing = FastOutSlowInEasing),
                    initialOffsetX = { fullWidth -> -fullWidth / 8 },
                ) + fadeIn(tween(STANDARD_MS - 30)) + scaleIn(
                    initialScale = 0.97f,
                    animationSpec = tween(STANDARD_MS, easing = FastOutSlowInEasing),
                )
                ) togetherWith (
                slideOutHorizontally(
                    animationSpec = tween(FAST_MS + 40, easing = FastOutSlowInEasing),
                    targetOffsetX = { fullWidth -> fullWidth / 4 },
                ) + fadeOut(tween(FAST_MS)) + scaleOut(
                    targetScale = 0.96f,
                    animationSpec = tween(FAST_MS + 30),
                )
                )
        }
    }

    fun rootCrossfade(reducedMotion: Boolean = false): ContentTransform {
        if (reducedMotion) {
            return fadeIn(tween(120)) togetherWith fadeOut(tween(90))
        }
        return (
            fadeIn(tween(300, easing = FastOutSlowInEasing)) + scaleIn(
                initialScale = 0.97f,
                animationSpec = tween(320, easing = FastOutSlowInEasing),
            )
            ) togetherWith (
            fadeOut(tween(220, easing = FastOutSlowInEasing)) + scaleOut(
                targetScale = 1.02f,
                animationSpec = tween(220),
            )
            )
    }

    fun modalOverlayFadeSlide(reducedMotion: Boolean = false): ContentTransform {
        if (reducedMotion) {
            return fadeIn(tween(100)) togetherWith fadeOut(tween(80))
        }
        return (
            slideInVertically(
                animationSpec = tween(STANDARD_MS, easing = FastOutSlowInEasing),
                initialOffsetY = { it / 14 },
            ) + fadeIn(tween(FAST_MS + 40)) + scaleIn(
                initialScale = 0.975f,
                animationSpec = tween(STANDARD_MS, easing = FastOutSlowInEasing),
            )
            ) togetherWith (
            slideOutVertically(
                animationSpec = tween(FAST_MS + 20, easing = FastOutSlowInEasing),
                targetOffsetY = { it / 16 },
            ) + fadeOut(tween(FAST_MS - 20))
            )
    }
}

/**
 * Adds a tactile spring press-scale animation bound to an existing [MutableInteractionSource].
 */
fun Modifier.everniaPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.95f,
): Modifier = composed {
    val reducedMotion = LocalEverniaThemeExtras.current.reducedMotion
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) pressedScale else 1f,
        animationSpec = EverniaMotion.bouncySpring(),
        label = "evernia_press_scale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Drop-in replacement for [Modifier.clickable] with ripple + tactile spring bounce on every touch.
 */
fun Modifier.everniaBounceClick(
    enabled: Boolean = true,
    pressedScale: Float = 0.955f,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val reducedMotion = LocalEverniaThemeExtras.current.reducedMotion
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reducedMotion) pressedScale else 1f,
        animationSpec = EverniaMotion.bouncySpring(),
        label = "evernia_bounce_click",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = enabled,
            role = role,
            onClick = onClick,
        )
}

/**
 * Subtle spring scale pop for active icons (e.g., NavigationBar tab icon, Like heart, Follow check).
 */
fun Modifier.everniaPopScale(
    active: Boolean,
    activeScale: Float = 1.14f,
): Modifier = composed {
    val reducedMotion = LocalEverniaThemeExtras.current.reducedMotion
    val scale by animateFloatAsState(
        targetValue = if (active && !reducedMotion) activeScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.50f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "evernia_pop_scale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Gentle staggered fade + slide-up reveal for dashboard/feed sections & cards.
 */
@Composable
fun EverniaAnimatedReveal(
    delayMillis: Int = 0,
    content: @Composable () -> Unit,
) {
    val reducedMotion = LocalEverniaThemeExtras.current.reducedMotion
    var visible by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            if (delayMillis > 0) delay(delayMillis.toLong())
            visible = true
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) {
            fadeIn(tween(80))
        } else {
            fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                slideInVertically(
                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                    initialOffsetY = { (it * 0.14f).toInt().coerceAtMost(42) },
                ) +
                scaleIn(
                    initialScale = 0.975f,
                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                )
        },
        exit = fadeOut(tween(120)),
    ) {
        content()
    }
}
