package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.CategoryGroup
import com.example.data.model.WardrobeColorPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Renders a realistic, 3D-shaded textured garment hanging from a brushed metallic coat hanger.
 * - Without a photo: generates an authentic tactile fabric weave (Oxford, Poplin, Flannel Plaid,
 *   Selvedge Denim, Merino Knit, Wool Herringbone, Cotton Twill, Linen Slub, Jersey, Fleece, Leather).
 * - With an uploaded photo (Camera, Gallery, or Online URL): either maps the uploaded fabric/photo
 *   directly into the 3D garment silhouette (drapePhotoIn3D = true) or suspends the clean photo/cutout
 *   beneath the metallic coat hanger (drapePhotoIn3D = false).
 */
@Composable
fun GarmentRackVisual(
    imagePath: String?,
    categoryGroup: String,
    subcategory: String,
    colorName: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    fabric: String = "",
    itemName: String = "",
    previewBitmap: Bitmap? = null,
    drapePhotoIn3D: Boolean = true,
    lightShift: Float = 0f,
    // Animation hooks. They are read while drawing, so changing them does not recompose.
    garmentSway: () -> Float = { 0f },
    floorShadowAlpha: () -> Float = { 1f },
    onImageReady: () -> Unit = {},
) {
    val fileExists = !imagePath.isNullOrBlank() && File(imagePath).exists()
    val hasPhotoSource = previewBitmap != null || fileExists

    // Decode local photo asynchronously when draping inside the 3D Canvas silhouette
    val cacheKey = if (fileExists) "$imagePath:${File(imagePath!!).lastModified()}" else null
    val loadedFileBitmap by produceState<ImageBitmap?>(
        initialValue = cacheKey?.takeIf { drapePhotoIn3D }?.let { drapeCache.get(it) },
        imagePath,
        drapePhotoIn3D,
    ) {
        value = if (previewBitmap == null && fileExists && drapePhotoIn3D) {
            cacheKey?.let { drapeCache.get(it) } ?: withContext(Dispatchers.IO) {
                try {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeFile(imagePath, opts)?.asImageBitmap()
                        ?.also { decoded -> cacheKey?.let { drapeCache.put(it, decoded) } }
                } catch (_: Exception) {
                    null
                }
            }
        } else {
            null
        }
    }

    val drapeImage: ImageBitmap? = remember(previewBitmap, loadedFileBitmap, drapePhotoIn3D) {
        if (!drapePhotoIn3D) null
        else previewBitmap?.asImageBitmap() ?: loadedFileBitmap
    }

    val baseColor = if (colorName.isNotBlank()) {
        Color(WardrobeColorPalette.hexForName(colorName))
    } else {
        MaterialTheme.colorScheme.primary
    }
    val weave = remember(fabric, subcategory, itemName) {
        FabricWeave.infer(fabric, subcategory, itemName)
    }
    val weaveTile = remember(baseColor, weave) {
        FabricTextureEngine.getWeaveTile(baseColor, weave)
    }
    val weaveBrush = remember(weaveTile) {
        ShaderBrush(ImageShader(weaveTile, TileMode.Repeated, TileMode.Repeated))
    }

    val metalHighlight = Color(0xFFE4ECF4)
    val metalMid = Color(0xFF8392A2)
    val metalShadow = Color(0xFF333E4B)
    val sub = subcategory.lowercase()
    val isTrouserHanger = categoryGroup == CategoryGroup.BOTTOMS.name &&
        (sub.contains("jean") || sub.contains("trouser") || sub.contains("short") ||
            sub.contains("jogger") || sub.contains("pant") || sub.contains("chino"))
    val isFootwear = sub.contains("footwear") || sub.contains("shoe") || sub.contains("sneaker") || sub.contains("boot")
    val showRawPhotoCard = hasPhotoSource && !drapePhotoIn3D

    val waitingForDrape = drapePhotoIn3D && previewBitmap == null && fileExists && drapeImage == null
    LaunchedEffect(showRawPhotoCard, waitingForDrape) {
        if (!showRawPhotoCard && !waitingForDrape) onImageReady()
    }

    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawHangerHookAndBar(
                isTrouser = isTrouserHanger,
                isFootwear = isFootwear,
                highlight = metalHighlight,
                mid = metalMid,
                shadow = metalShadow,
            )
            if (!showRawPhotoCard) {
                swayed(garmentSway()) {
                    drawTexturedGarment(
                        group = categoryGroup,
                        subcategory = sub,
                        base = baseColor,
                        weaveBrush = weaveBrush,
                        drapePhoto = drapeImage,
                        lightShift = lightShift,
                        floorShadowAlpha = floorShadowAlpha(),
                    )
                }
            }
        }

        // Full photo/cutout mode suspended directly beneath the metallic hanger
        if (showRawPhotoCard) {
            val isPngCutout = imagePath?.endsWith(".png", ignoreCase = true) == true ||
                previewBitmap?.hasAlpha() == true
            val model: Any = previewBitmap ?: File(imagePath!!)
            AsyncImage(
                model = model,
                contentDescription = contentDescription,
                contentScale = if (isPngCutout) ContentScale.Fit else ContentScale.Crop,
                onSuccess = { onImageReady() },
                onError = { onImageReady() },
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent { swayed(garmentSway()) { this@drawWithContent.drawContent() } }
                    .padding(top = 56.dp, start = 18.dp, end = 18.dp, bottom = 18.dp)
                    .then(if (isPngCutout) Modifier else Modifier.clip(RoundedCornerShape(16.dp))),
            )
        }
    }
}

/** Decoded drape photos, so a second copy of a garment can draw its photo on the first frame. */
private val drapeCache = object : LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
}

/** Shears everything below the hanger shoulders, so the hem trails like hanging cloth. */
private inline fun DrawScope.swayed(amount: Float, block: DrawScope.() -> Unit) {
    if (amount == 0f) {
        block()
        return
    }
    val pivotY = size.height * 0.2f
    val canvas = drawContext.canvas
    canvas.save()
    canvas.translate(0f, pivotY)
    canvas.skew(amount, 0f)
    canvas.translate(0f, -pivotY)
    block()
    canvas.restore()
}

private fun DrawScope.drawHangerHookAndBar(
    isTrouser: Boolean,
    isFootwear: Boolean,
    highlight: Color,
    mid: Color,
    shadow: Color,
) {
    val cx = size.width / 2f
    val w = size.width
    val h = size.height

    if (isFootwear) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.44f), Color.Transparent),
                center = Offset(cx, h * 0.80f),
                radius = w * 0.42f,
            ),
            topLeft = Offset(cx - w * 0.40f, h * 0.72f),
            size = Size(w * 0.80f, h * 0.16f),
        )
        return
    }

    val hookStroke = Stroke(width = w * 0.022f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val metalBrush = Brush.linearGradient(
        colors = listOf(highlight, mid, shadow, highlight),
        start = Offset(cx - w * 0.1f, 0f),
        end = Offset(cx + w * 0.1f, h * 0.22f),
    )

    val hookPath = Path().apply {
        moveTo(cx, h * 0.145f)
        lineTo(cx, h * 0.105f)
        cubicTo(cx, h * 0.085f, cx + w * 0.06f, h * 0.07f, cx + w * 0.055f, h * 0.032f)
        cubicTo(cx + w * 0.05f, h * 0.002f, cx - w * 0.055f, h * 0.002f, cx - w * 0.05f, h * 0.042f)
    }
    drawPath(hookPath, brush = metalBrush, style = hookStroke)

    if (isTrouser) {
        val barY = h * 0.165f
        val barLeft = w * 0.18f
        val barRight = w * 0.82f
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(highlight, mid, shadow),
                startY = barY - 6f,
                endY = barY + 8f,
            ),
            topLeft = Offset(barLeft, barY),
            size = Size(barRight - barLeft, h * 0.024f),
            cornerRadius = CornerRadius(6f, 6f),
        )
        val clipW = w * 0.065f
        val clipH = h * 0.058f
        listOf(w * 0.24f, w * 0.76f - clipW).forEach { clipX ->
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(highlight, mid, shadow)),
                topLeft = Offset(clipX, barY - 4f),
                size = Size(clipW, clipH),
                cornerRadius = CornerRadius(4f, 4f),
            )
        }
    } else {
        val shoulderPath = Path().apply {
            moveTo(cx, h * 0.135f)
            quadraticTo(w * 0.26f, h * 0.19f, w * 0.13f, h * 0.255f)
            lineTo(w * 0.16f, h * 0.28f)
            quadraticTo(w * 0.34f, h * 0.225f, cx, h * 0.21f)
            quadraticTo(w * 0.66f, h * 0.225f, w * 0.84f, h * 0.28f)
            lineTo(w * 0.87f, h * 0.255f)
            quadraticTo(w * 0.74f, h * 0.19f, cx, h * 0.135f)
            close()
        }
        drawPath(
            shoulderPath,
            brush = Brush.linearGradient(
                colors = listOf(shadow, mid, highlight.copy(alpha = 0.88f), shadow),
                start = Offset(w * 0.13f, h * 0.14f),
                end = Offset(w * 0.87f, h * 0.28f),
            ),
        )
    }
}

private fun DrawScope.drawTexturedGarment(
    group: String,
    subcategory: String,
    base: Color,
    weaveBrush: ShaderBrush,
    drapePhoto: ImageBitmap?,
    lightShift: Float,
    floorShadowAlpha: Float,
) {
    val w = size.width
    val h = size.height
    val cx = w / 2f

    val lightStop = (0.40f + lightShift * 0.45f).coerceIn(0.18f, 0.78f)
    val luma = 0.299f * base.red + 0.587f * base.green + 0.114f * base.blue
    val rimStroke = lerp(base, Color(0xFFD2E2F0), 0.45f).copy(alpha = 0.58f)
    val detailLine = if (luma > 0.62f || drapePhoto != null) {
        Color.Black.copy(alpha = 0.28f)
    } else {
        Color.White.copy(alpha = 0.26f)
    }
    val lightTone = lerp(base, Color(0xFFF0F6FC), 0.28f)

    // Dynamic 3D cylindrical drapery shadow overlay (applied on top of BOTH fabric texture & uploaded photo)
    val draperyOverlay = Brush.horizontalGradient(
        colorStops = arrayOf(
            0.0f to Color.Black.copy(alpha = if (drapePhoto != null) 0.28f else 0.36f),
            (lightStop * 0.55f).coerceIn(0.05f, 0.35f) to Color.Black.copy(alpha = 0.08f),
            lightStop to Color.White.copy(alpha = if (drapePhoto != null) 0.14f else 0.20f),
            (lightStop + 0.26f).coerceIn(0.45f, 0.88f) to Color.Black.copy(alpha = 0.10f),
            1.0f to Color.Black.copy(alpha = if (drapePhoto != null) 0.34f else 0.44f),
        ),
    )

    // Soft floating floor shadow beneath garment
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.Black.copy(alpha = 0.44f * floorShadowAlpha), Color.Transparent),
            center = Offset(cx, h * 0.90f),
            radius = w * 0.36f,
        ),
        topLeft = Offset(cx - w * 0.36f, h * 0.84f),
        size = Size(w * 0.72f, h * 0.12f),
    )

    fun fillSurface(path: Path) {
        clipPath(path) {
            if (drapePhoto != null) {
                drawCenterCropImage(drapePhoto, w, h)
                // Gentle woven lighting overlay so the photo feels draped onto the 3D hanger
                drawRect(brush = draperyOverlay, size = size)
            } else {
                drawRect(brush = weaveBrush, size = size)
                drawRect(brush = draperyOverlay, size = size)
            }
            // Subtle vertical fabric drape creases
            drawLine(
                Color.Black.copy(alpha = 0.11f),
                Offset(w * 0.31f, h * 0.35f),
                Offset(w * 0.29f, h * 0.84f),
                strokeWidth = w * 0.032f,
            )
            drawLine(
                Color.White.copy(alpha = 0.08f),
                Offset(w * 0.35f, h * 0.38f),
                Offset(w * 0.33f, h * 0.82f),
                strokeWidth = w * 0.02f,
            )
            drawLine(
                Color.Black.copy(alpha = 0.14f),
                Offset(w * 0.69f, h * 0.36f),
                Offset(w * 0.71f, h * 0.84f),
                strokeWidth = w * 0.03f,
            )
        }
        drawPath(path, color = rimStroke, style = Stroke(width = 2.4f))
    }

    when {
        subcategory.contains("footwear") || subcategory.contains("shoe") || subcategory.contains("sneaker") || subcategory.contains("boot") -> {
            val shoe = Path().apply {
                moveTo(w * 0.14f, h * 0.66f)
                quadraticTo(w * 0.12f, h * 0.49f, w * 0.24f, h * 0.43f)
                lineTo(w * 0.40f, h * 0.48f)
                quadraticTo(w * 0.52f, h * 0.50f, w * 0.68f, h * 0.56f)
                quadraticTo(w * 0.88f, h * 0.59f, w * 0.88f, h * 0.69f)
                lineTo(w * 0.14f, h * 0.69f)
                close()
            }
            fillSurface(shoe)
            drawRoundRect(
                color = lerp(Color(0xFFE8EEF4), base, 0.16f),
                topLeft = Offset(w * 0.13f, h * 0.675f),
                size = Size(w * 0.76f, h * 0.068f),
                cornerRadius = CornerRadius(14f, 14f),
            )
            for (i in 0..3) {
                val x = w * (0.43f + i * 0.06f)
                val y = h * (0.49f + i * 0.02f)
                drawLine(detailLine, Offset(x, y), Offset(x + w * 0.02f, y + h * 0.032f), strokeWidth = 3.5f, cap = StrokeCap.Round)
            }
        }

        group == CategoryGroup.BOTTOMS.name -> {
            val waistY = h * 0.205f
            val legBottom = if (subcategory.contains("short")) h * 0.56f else h * 0.855f
            val crotchY = if (subcategory.contains("short")) h * 0.42f else h * 0.46f
            val pants = Path().apply {
                moveTo(w * 0.245f, waistY)
                lineTo(w * 0.755f, waistY)
                quadraticTo(w * 0.795f, h * 0.36f, w * 0.745f, legBottom)
                lineTo(w * 0.54f, legBottom)
                lineTo(cx, crotchY)
                lineTo(w * 0.46f, legBottom)
                lineTo(w * 0.255f, legBottom)
                quadraticTo(w * 0.205f, h * 0.36f, w * 0.245f, waistY)
                close()
            }
            fillSurface(pants)
            // Tailored waistband, fly & creases
            val isJeans = subcategory.contains("jean")
            val stitchColor = if (isJeans) Color(0xFFD6A75C).copy(alpha = 0.65f) else detailLine
            drawLine(stitchColor, Offset(w * 0.245f, waistY + h * 0.042f), Offset(w * 0.755f, waistY + h * 0.042f), strokeWidth = 2.6f)
            drawLine(stitchColor, Offset(cx, waistY + h * 0.042f), Offset(cx, crotchY - h * 0.02f), strokeWidth = 2.2f)
            drawCircle(stitchColor, radius = w * 0.014f, center = Offset(cx, waistY + h * 0.022f))
            // Pocket scoops
            drawLine(stitchColor, Offset(w * 0.26f, waistY + h * 0.045f), Offset(w * 0.36f, waistY + h * 0.12f), strokeWidth = 2.2f)
            drawLine(stitchColor, Offset(w * 0.74f, waistY + h * 0.045f), Offset(w * 0.64f, waistY + h * 0.12f), strokeWidth = 2.2f)
            // Crisp trouser center creases
            drawLine(Color.White.copy(alpha = 0.16f), Offset(w * 0.36f, waistY + h * 0.10f), Offset(w * 0.35f, legBottom - h * 0.03f), strokeWidth = 2.4f)
            drawLine(Color.White.copy(alpha = 0.16f), Offset(w * 0.64f, waistY + h * 0.10f), Offset(w * 0.65f, legBottom - h * 0.03f), strokeWidth = 2.4f)
            listOf(0.32f, 0.45f, 0.55f, 0.68f).forEach { rx ->
                drawLine(detailLine, Offset(w * rx, waistY), Offset(w * rx, waistY + h * 0.04f), strokeWidth = 3f)
            }
        }

        subcategory.contains("jacket") || subcategory.contains("coat") || subcategory.contains("blazer") -> {
            val jacket = Path().apply {
                moveTo(w * 0.38f, h * 0.175f)
                lineTo(w * 0.14f, h * 0.255f)
                lineTo(w * 0.05f, h * 0.68f)
                lineTo(w * 0.21f, h * 0.695f)
                lineTo(w * 0.26f, h * 0.43f)
                lineTo(w * 0.25f, h * 0.855f)
                lineTo(w * 0.75f, h * 0.855f)
                lineTo(w * 0.74f, h * 0.43f)
                lineTo(w * 0.79f, h * 0.695f)
                lineTo(w * 0.95f, h * 0.68f)
                lineTo(w * 0.86f, h * 0.255f)
                lineTo(w * 0.62f, h * 0.175f)
                quadraticTo(cx, h * 0.24f, w * 0.38f, h * 0.175f)
                close()
            }
            fillSurface(jacket)

            val innerV = Path().apply {
                moveTo(w * 0.38f, h * 0.175f)
                lineTo(cx, h * 0.48f)
                lineTo(w * 0.62f, h * 0.175f)
                close()
            }
            drawPath(innerV, color = Color.Black.copy(alpha = 0.46f))
            drawLine(rimStroke, Offset(w * 0.36f, h * 0.19f), Offset(cx, h * 0.50f), strokeWidth = 4f)
            drawLine(rimStroke, Offset(w * 0.64f, h * 0.19f), Offset(cx, h * 0.50f), strokeWidth = 4f)
            drawLine(detailLine, Offset(cx, h * 0.50f), Offset(cx, h * 0.855f), strokeWidth = 2.4f)
            drawCircle(detailLine, radius = w * 0.017f, center = Offset(cx, h * 0.58f))
            drawCircle(detailLine, radius = w * 0.017f, center = Offset(cx, h * 0.66f))
            drawLine(detailLine, Offset(w * 0.30f, h * 0.66f), Offset(w * 0.42f, h * 0.66f), strokeWidth = 3f)
            drawLine(detailLine, Offset(w * 0.58f, h * 0.66f), Offset(w * 0.70f, h * 0.66f), strokeWidth = 3f)
        }

        subcategory.contains("hoodie") || subcategory.contains("sweater") -> {
            val isHoodie = subcategory.contains("hoodie")
            val top = Path().apply {
                moveTo(w * 0.36f, h * 0.18f)
                lineTo(w * 0.14f, h * 0.255f)
                lineTo(w * 0.06f, h * 0.67f)
                lineTo(w * 0.21f, h * 0.685f)
                lineTo(w * 0.26f, h * 0.43f)
                lineTo(w * 0.25f, h * 0.80f)
                lineTo(w * 0.75f, h * 0.80f)
                lineTo(w * 0.74f, h * 0.43f)
                lineTo(w * 0.79f, h * 0.685f)
                lineTo(w * 0.94f, h * 0.67f)
                lineTo(w * 0.86f, h * 0.255f)
                lineTo(w * 0.64f, h * 0.18f)
                quadraticTo(cx, h * 0.26f, w * 0.36f, h * 0.18f)
                close()
            }
            fillSurface(top)
            drawLine(detailLine, Offset(w * 0.25f, h * 0.755f), Offset(w * 0.75f, h * 0.755f), strokeWidth = 3.5f)
            if (isHoodie) {
                drawLine(detailLine, Offset(cx, h * 0.24f), Offset(cx, h * 0.755f), strokeWidth = 2.4f)
                drawLine(Color.White.copy(alpha = 0.56f), Offset(cx - w * 0.04f, h * 0.22f), Offset(cx - w * 0.045f, h * 0.38f), strokeWidth = 2.8f, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.56f), Offset(cx + w * 0.04f, h * 0.22f), Offset(cx + w * 0.045f, h * 0.38f), strokeWidth = 2.8f, cap = StrokeCap.Round)
            } else {
                // Ribbed collar & cuff bands
                drawLine(detailLine, Offset(w * 0.36f, h * 0.195f), Offset(w * 0.64f, h * 0.195f), strokeWidth = 3.2f)
                drawLine(detailLine, Offset(w * 0.065f, h * 0.64f), Offset(w * 0.21f, h * 0.655f), strokeWidth = 3f)
                drawLine(detailLine, Offset(w * 0.935f, h * 0.64f), Offset(w * 0.79f, h * 0.655f), strokeWidth = 3f)
            }
        }

        subcategory.contains("t-shirt") || subcategory.contains("polo") || group == CategoryGroup.INNERWEAR.name || group == CategoryGroup.ESSENTIALS.name -> {
            val isEssential = group == CategoryGroup.ESSENTIALS.name || group == CategoryGroup.INNERWEAR.name
            if (isEssential && subcategory.contains("sock")) {
                val sock = Path().apply {
                    moveTo(w * 0.38f, h * 0.28f)
                    lineTo(w * 0.56f, h * 0.28f)
                    lineTo(w * 0.56f, h * 0.62f)
                    quadraticTo(w * 0.74f, h * 0.65f, w * 0.72f, h * 0.76f)
                    quadraticTo(w * 0.50f, h * 0.80f, w * 0.38f, h * 0.66f)
                    close()
                }
                fillSurface(sock)
                drawLine(detailLine, Offset(w * 0.38f, h * 0.35f), Offset(w * 0.56f, h * 0.35f), strokeWidth = 3f)
            } else if (isEssential && subcategory.contains("underwear")) {
                val brief = Path().apply {
                    moveTo(w * 0.20f, h * 0.34f)
                    lineTo(w * 0.80f, h * 0.34f)
                    lineTo(w * 0.84f, h * 0.56f)
                    quadraticTo(w * 0.62f, h * 0.62f, w * 0.56f, h * 0.72f)
                    lineTo(w * 0.44f, h * 0.72f)
                    quadraticTo(w * 0.38f, h * 0.62f, w * 0.16f, h * 0.56f)
                    close()
                }
                fillSurface(brief)
                drawLine(detailLine, Offset(w * 0.20f, h * 0.39f), Offset(w * 0.80f, h * 0.39f), strokeWidth = 4f)
            } else {
                val tee = Path().apply {
                    moveTo(w * 0.38f, h * 0.185f)
                    lineTo(w * 0.14f, h * 0.265f)
                    lineTo(w * 0.06f, h * 0.44f)
                    lineTo(w * 0.23f, h * 0.49f)
                    lineTo(w * 0.26f, h * 0.38f)
                    lineTo(w * 0.25f, h * 0.79f)
                    lineTo(w * 0.75f, h * 0.79f)
                    lineTo(w * 0.74f, h * 0.38f)
                    lineTo(w * 0.77f, h * 0.49f)
                    lineTo(w * 0.94f, h * 0.44f)
                    lineTo(w * 0.86f, h * 0.265f)
                    lineTo(w * 0.62f, h * 0.185f)
                    quadraticTo(cx, h * 0.27f, w * 0.38f, h * 0.185f)
                    close()
                }
                fillSurface(tee)
                // Neckline rib
                val rib = Path().apply {
                    moveTo(w * 0.38f, h * 0.19f)
                    quadraticTo(cx, h * 0.275f, w * 0.62f, h * 0.19f)
                }
                drawPath(rib, color = detailLine, style = Stroke(width = 3.2f))
                if (subcategory.contains("polo")) {
                    drawLine(detailLine, Offset(cx, h * 0.24f), Offset(cx, h * 0.40f), strokeWidth = 2.6f)
                    drawCircle(detailLine, radius = w * 0.012f, center = Offset(cx, h * 0.29f))
                    drawCircle(detailLine, radius = w * 0.012f, center = Offset(cx, h * 0.35f))
                }
            }
        }

        else -> {
            // Tailored Long-Sleeve Button-Down Shirt
            val shirt = Path().apply {
                moveTo(w * 0.38f, h * 0.18f)
                lineTo(w * 0.14f, h * 0.255f)
                lineTo(w * 0.05f, h * 0.66f)
                lineTo(w * 0.20f, h * 0.68f)
                lineTo(w * 0.26f, h * 0.43f)
                lineTo(w * 0.25f, h * 0.82f)
                quadraticTo(cx, h * 0.855f, w * 0.75f, h * 0.82f)
                lineTo(w * 0.74f, h * 0.43f)
                lineTo(w * 0.80f, h * 0.68f)
                lineTo(w * 0.95f, h * 0.66f)
                lineTo(w * 0.86f, h * 0.255f)
                lineTo(w * 0.62f, h * 0.18f)
                quadraticTo(cx, h * 0.235f, w * 0.38f, h * 0.18f)
                close()
            }
            fillSurface(shirt)

            // Crisp collar wings (keep photo/texture visible underneath via subtle shading!)
            val leftCollar = Path().apply {
                moveTo(w * 0.38f, h * 0.18f)
                lineTo(cx, h * 0.24f)
                lineTo(w * 0.42f, h * 0.285f)
                close()
            }
            val rightCollar = Path().apply {
                moveTo(w * 0.62f, h * 0.18f)
                lineTo(cx, h * 0.24f)
                lineTo(w * 0.58f, h * 0.285f)
                close()
            }
            if (drapePhoto == null) {
                drawPath(leftCollar, color = lightTone.copy(alpha = 0.86f))
                drawPath(rightCollar, color = lightTone.copy(alpha = 0.86f))
            } else {
                drawPath(leftCollar, color = Color.White.copy(alpha = 0.18f))
                drawPath(rightCollar, color = Color.White.copy(alpha = 0.18f))
            }
            drawPath(leftCollar, color = detailLine, style = Stroke(width = 2.0f))
            drawPath(rightCollar, color = detailLine, style = Stroke(width = 2.0f))

            // Center placket, cuff seams, buttons & pocket outline
            drawLine(detailLine, Offset(cx, h * 0.24f), Offset(cx, h * 0.835f), strokeWidth = 2.2f)
            drawLine(detailLine, Offset(w * 0.055f, h * 0.625f), Offset(w * 0.205f, h * 0.642f), strokeWidth = 2.2f)
            drawLine(detailLine, Offset(w * 0.945f, h * 0.625f), Offset(w * 0.795f, h * 0.642f), strokeWidth = 2.2f)
            for (i in 0..5) {
                drawCircle(detailLine, radius = w * 0.012f, center = Offset(cx, h * (0.31f + i * 0.085f)))
            }
            drawRoundRect(
                color = detailLine,
                topLeft = Offset(w * 0.56f, h * 0.37f),
                size = Size(w * 0.11f, h * 0.11f),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(width = 1.8f),
            )
        }
    }
}

private fun DrawScope.drawCenterCropImage(image: ImageBitmap, canvasW: Float, canvasH: Float) {
    val imgW = image.width.toFloat()
    val imgH = image.height.toFloat()
    if (imgW <= 0f || imgH <= 0f) return
    val targetTop = canvasH * 0.16f
    val targetH = canvasH * 0.72f
    val scale = max(canvasW / imgW, targetH / imgH)
    val srcW = (canvasW / scale).roundToInt().coerceIn(1, image.width)
    val srcH = (targetH / scale).roundToInt().coerceIn(1, image.height)
    val srcX = ((image.width - srcW) / 2).coerceAtLeast(0)
    val srcY = ((image.height - srcH) / 2).coerceAtLeast(0)

    drawImage(
        image = image,
        srcOffset = IntOffset(srcX, srcY),
        srcSize = IntSize(srcW, srcH),
        dstOffset = IntOffset(0, targetTop.roundToInt()),
        dstSize = IntSize(canvasW.roundToInt(), targetH.roundToInt()),
    )
}
