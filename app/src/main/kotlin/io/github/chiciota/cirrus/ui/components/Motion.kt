package io.github.chiciota.cirrus.ui.components

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.navigation3.ui.LocalNavAnimatedContentScope

/**
 * The app's whole motion vocabulary: a card that opens into its detail panel, screens that glide in
 * over the sky, charts that draw themselves once, a soft press, and short fades. There is no
 * weather animation.
 *
 * Compose scales every duration by the system animator setting, so all of this turns into instant
 * changes when the user removes animations in Android settings.
 */
object CirrusMotion {
    val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

    const val CHART_REVEAL_MS = 700
    const val FADE_IN_MS = 220
    const val FADE_OUT_MS = 110
    private const val GLIDE_MS = 420

    /** For a card that opens into its own screen: the panel does the moving, the rest only fades. */
    fun panelTransition(): ContentTransform =
        fadeIn(tween(FADE_IN_MS, delayMillis = FADE_OUT_MS / 2, easing = EaseOut)) togetherWith
            fadeOut(tween(FADE_OUT_MS, easing = EaseOut))

    /**
     * For screens that no card opens into, such as settings: they glide in over the still sky, and
     * going back is the same way in reverse. The old content leaves first, so two screens of text
     * never overlap. Only layers move, so nothing is measured or drawn again on the way.
     */
    fun pageTransition(isBack: Boolean): ContentTransform {
        val direction = if (isBack) -1 else 1
        val enter = tween<Float>(FADE_IN_MS, delayMillis = FADE_OUT_MS / 2, easing = EaseOut)
        val glide = tween<IntOffset>(GLIDE_MS, delayMillis = FADE_OUT_MS / 2, easing = EaseOut)
        val leave = tween<IntOffset>(FADE_OUT_MS, easing = EaseOut)
        return (fadeIn(enter) + slideInHorizontally(glide) { direction * it / 5 }) togetherWith
            (fadeOut(tween(FADE_OUT_MS, easing = EaseOut)) + slideOutHorizontally(leave) { -direction * it / 16 })
    }

    /**
     * Going back with the finger still on the screen, so this runs at the finger's speed and can be
     * turned around. The page follows the finger and hands over halfway, instead of vanishing at the
     * first touch as the quick exit of [pageTransition] would.
     */
    fun draggedPageTransition(): ContentTransform {
        val half = GLIDE_MS / 2
        val glide = tween<IntOffset>(GLIDE_MS, easing = LinearOutSlowInEasing)
        val enter = fadeIn(tween(half, delayMillis = half, easing = LinearEasing)) + slideInHorizontally(glide) { -it / 8 }
        val exit = fadeOut(tween(half, easing = LinearEasing)) + slideOutHorizontally(glide) { it / 5 }
        return enter togetherWith exit
    }

    fun <T> contentSwap(): AnimatedContentTransitionScope<T>.() -> ContentTransform = {
        fadeIn(tween(FADE_IN_MS, easing = EaseOut)) togetherWith fadeOut(tween(FADE_OUT_MS))
    }
}

val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/** Lets a surface on one screen morph into the surface with the same [key] on the next one. */
@Composable
fun Modifier.sharedPanel(key: Any, shape: RoundedCornerShape): Modifier {
    val scope = LocalSharedTransitionScope.current ?: return this
    val visibilityScope = LocalNavAnimatedContentScope.current
    return with(scope) {
        this@sharedPanel.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibilityScope,
            enter = fadeIn(tween(CirrusMotion.FADE_IN_MS, easing = CirrusMotion.EaseOut)),
            exit = fadeOut(tween(CirrusMotion.FADE_OUT_MS)),
            boundsTransform = { _, _ ->
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = Rect.VisibilityThreshold,
                )
            },
            // Anchored at the top, so a tall panel opens from its title and not from its middle.
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
                contentScale = ContentScale.FillWidth,
                alignment = Alignment.TopCenter,
            ),
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}

/**
 * Progress from 0 to 1 that plays once and stays at 1 after navigation or rotation. Read it only
 * while drawing, so the animation never recomposes or re-measures anything.
 *
 * @param isOnScreen false while the content is only prepared ahead of a scroll, so the animation
 * waits until somebody can see it.
 */
@Composable
fun rememberRevealOnce(
    durationMillis: Int = CirrusMotion.CHART_REVEAL_MS,
    isOnScreen: Boolean = true,
): () -> Float {
    var revealed by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (revealed) 1f else 0f) }
    LaunchedEffect(isOnScreen) {
        if (isOnScreen && !revealed) {
            revealed = true
            progress.animateTo(1f, tween(durationMillis, easing = CirrusMotion.EaseOut))
        }
    }
    return remember(progress) { { progress.value } }
}

/** A list row that glides to its new place, fades in when added and leaves faster than it came. */
@Composable
fun LazyItemScope.glidingItem(): Modifier = Modifier.animateItem(
    fadeInSpec = tween(CirrusMotion.FADE_IN_MS, easing = CirrusMotion.EaseOut),
    fadeOutSpec = tween(CirrusMotion.FADE_OUT_MS),
)
