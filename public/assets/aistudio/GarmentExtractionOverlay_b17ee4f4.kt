package com.example.ui.components

import android.view.ViewGroup
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.data.local.ClothingItemEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** A garment taken off the rack. [source] is where it hung, in screen pixels. */
data class GarmentExtraction(val itemId: String, val source: Rect)

private val ReturnEasing = CubicBezierEasing(0.45f, 0f, 0.2f, 1f)

/**
 * Flies a garment and its hanger from the rack to the centre of the screen, lets it float,
 * and returns it to exactly where it came from. Progress 0 is the rack pose, 1 is presented.
 */
@Composable
fun GarmentExtractionOverlay(
    item: ClothingItemEntity,
    source: Rect,
    drapePhotoIn3D: Boolean,
    onLiftedChange: (Boolean) -> Unit,
    onDismissed: () -> Unit,
) {
    var closing by remember { mutableStateOf(false) }
    var imageReady by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf<Offset?>(null) }
    var seconds by remember { mutableFloatStateOf(0f) }
    val progress = remember { Animatable(0f) }
    val swing = remember { Animatable(0f) }

    Dialog(
        onDismissRequest = { closing = true },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            // We draw our own dimming and motion, so switch off the window's.
            window?.setWindowAnimations(0)
            window?.setDimAmount(0f)
            window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        LaunchedEffect(closing) {
            if (!closing) {
                // Keep the rack copy visible until this copy is ready to draw.
                withTimeoutOrNull(400) { snapshotFlow { imageReady && origin != null }.first { it } }
                repeat(2) { withFrameNanos { } }
                onLiftedChange(true)
                launch {
                    swing.animateTo(
                        targetValue = 0f,
                        initialVelocity = 55f,
                        animationSpec = spring(dampingRatio = 0.18f, stiffness = 45f),
                    )
                }
                progress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 90f))
            } else {
                launch { swing.animateTo(0f, tween(360)) }
                progress.animateTo(0f, tween(durationMillis = 580, easing = ReturnEasing))
                onLiftedChange(false)
                repeat(2) { withFrameNanos { } }
                onDismissed()
            }
        }

        // Clock for the idle float. Skipped when the system has animations turned off.
        LaunchedEffect(Unit) {
            if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
            val start = withFrameNanos { it }
            while (true) {
                withFrameNanos { seconds = (it - start) / 1_000_000_000f }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { origin = it.positionOnScreen() }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { closing = true },
        ) {
            val stageW = constraints.maxWidth.toFloat()
            val stageH = constraints.maxHeight.toFloat()
            val density = LocalDensity.current
            val spotlight = MaterialTheme.colorScheme.primary

            Canvas(Modifier.fillMaxSize()) {
                val p = progress.value.coerceIn(0f, 1f)
                drawRect(Color.Black.copy(alpha = 0.82f * p))
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(spotlight.copy(alpha = 0.30f * p), Color.Transparent),
                        center = Offset(size.width / 2f, size.height * 0.30f),
                        radius = size.width * 0.85f,
                    ),
                )
                // Floor shadow tightens and fades as the garment floats higher.
                val lift = sin(seconds * 1.6f) * p
                val shadowW = size.width * (0.56f - 0.04f * lift)
                val top = Offset((size.width - shadowW) / 2f, size.height * 0.79f)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Black.copy(alpha = (0.70f - 0.10f * lift) * p), Color.Transparent),
                        center = Offset(size.width / 2f, top.y + size.height * 0.02f),
                        radius = shadowW / 2f,
                    ),
                    topLeft = top,
                    size = Size(shadowW, size.height * 0.04f),
                )
            }

            val start = origin
            if (start != null) {
                val left = source.left - start.x
                val top = source.top - start.y
                val targetScale = min(stageW * 0.90f / source.width, stageH * 0.64f / source.height)
                val dx = stageW / 2f - (left + source.width / 2f)
                val dy = stageH * 0.45f - (top + source.height / 2f)

                Box(
                    modifier = Modifier
                        .absoluteOffset { IntOffset(left.roundToInt(), top.roundToInt()) }
                        .size(
                            with(density) { source.width.toDp() },
                            with(density) { source.height.toDp() },
                        )
                        // Outer layer: travel, depth and turn.
                        .graphicsLayer {
                            val p = progress.value
                            val idle = p.coerceIn(0f, 1f).let { it * it }
                            val arc = sin(PI.toFloat() * p.coerceIn(0f, 1f))
                            val scale = lerp(1f, targetScale, p)
                            scaleX = scale
                            scaleY = scale
                            translationX = dx * p
                            translationY = dy * p - arc * 28.dp.toPx() +
                                sin(seconds * 1.6f) * 7.dp.toPx() * idle
                            rotationY = -18f * arc + sin(seconds * 0.7f) * 7f * idle
                            cameraDistance = 16f * density.density
                        }
                        // Inner layer: pendulum swing about the hanger hook.
                        .graphicsLayer {
                            val p = progress.value.coerceIn(0f, 1f)
                            transformOrigin = TransformOrigin(0.5f, 0.02f)
                            rotationZ = swing.value * p + sin(seconds * 1.1f) * 1.4f * p * p
                        },
                ) {
                    GarmentRackVisual(
                        imagePath = item.imagePath,
                        categoryGroup = item.categoryGroup,
                        subcategory = item.subcategory,
                        colorName = item.color,
                        contentDescription = item.name,
                        fabric = item.fabric,
                        itemName = item.name,
                        drapePhotoIn3D = drapePhotoIn3D,
                        garmentSway = {
                            val p = progress.value.coerceIn(0f, 1f)
                            // Lags the hanger, like cloth following it.
                            (swing.value * 0.004f + sin(seconds * 1.1f - 0.9f) * 0.014f) * p
                        },
                        floorShadowAlpha = { 1f - progress.value.coerceIn(0f, 1f) },
                        onImageReady = { imageReady = true },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            IconButton(
                onClick = { closing = true },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                    .testTag("garment_extraction_close"),
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "Put garment back", tint = Color.White)
            }

            Text(
                text = item.name,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(24.dp)
                    .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) },
            )
        }
    }
}
