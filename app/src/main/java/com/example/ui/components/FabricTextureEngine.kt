package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.sin

enum class FabricWeave(val label: String) {
    OXFORD("Oxford Cotton"),
    POPLIN("Cotton Poplin"),
    FLANNEL("Brushed Flannel"),
    DENIM("Selvedge Denim"),
    KNIT("Merino Knit"),
    WOOL("Wool Herringbone"),
    TWILL("Cotton Twill"),
    LINEN("Linen Slub"),
    FLEECE("French Terry"),
    JERSEY("Supima Jersey"),
    LEATHER("Pebbled Leather");

    companion object {
        fun infer(fabricText: String, subcategory: String, name: String): FabricWeave {
            val combined = "$fabricText $subcategory $name".lowercase()
            return when {
                combined.contains("flannel") || combined.contains("plaid") || combined.contains("tartan") -> FLANNEL
                combined.contains("denim") || combined.contains("selvedge") || combined.contains("jean") -> DENIM
                combined.contains("linen") -> LINEN
                combined.contains("oxford") -> OXFORD
                combined.contains("poplin") -> POPLIN
                combined.contains("merino") || combined.contains("knit") || combined.contains("rib") ||
                    combined.contains("sweater") || combined.contains("lambswool") -> KNIT
                combined.contains("terry") || combined.contains("hoodie") || combined.contains("fleece") -> FLEECE
                combined.contains("leather") || combined.contains("calfskin") || combined.contains("sneaker") ||
                    combined.contains("shoe") || combined.contains("boot") -> LEATHER
                combined.contains("twill") || combined.contains("chino") || combined.contains("trouser") -> TWILL
                combined.contains("wool") || combined.contains("blazer") || combined.contains("suit") -> WOOL
                combined.contains("jersey") || combined.contains("supima") || combined.contains("t-shirt") ||
                    combined.contains("tee") -> JERSEY
                else -> OXFORD
            }
        }
    }
}

/**
 * Generates and caches tileable tactile fabric weave bitmaps so shirts, jackets, trousers,
 * and knitwear render with authentic surface grain instead of flat gradients.
 */
object FabricTextureEngine {
    private const val TILE_SIZE = 96
    private val cache = LruCache<String, ImageBitmap>(28)

    fun getWeaveTile(baseColor: Color, weave: FabricWeave): ImageBitmap {
        val key = "${baseColor.toArgb()}_${weave.name}"
        cache.get(key)?.let { return it }

        val bitmap = Bitmap.createBitmap(TILE_SIZE, TILE_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val baseInt = baseColor.toArgb()
        canvas.drawColor(baseInt)

        val luma = 0.299f * baseColor.red + 0.587f * baseColor.green + 0.114f * baseColor.blue
        val highlight = lerp(baseColor, Color.White, if (luma > 0.72f) 0.14f else 0.24f).toArgb()
        val shadow = lerp(baseColor, Color(0xFF06080C), if (luma > 0.72f) 0.14f else 0.30f).toArgb()
        val deepShadow = lerp(baseColor, Color(0xFF040508), if (luma > 0.72f) 0.24f else 0.44f).toArgb()
        val accentThread = lerp(baseColor, Color(0xFFCFD9E4), if (luma > 0.7f) 0.18f else 0.36f).toArgb()

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        when (weave) {
            FabricWeave.OXFORD -> {
                // Classic basketweave crosshatch with crisp warp/weft grain
                for (y in 0 until TILE_SIZE step 4) {
                    for (x in 0 until TILE_SIZE step 4) {
                        val alt = ((x / 4) + (y / 4)) % 2 == 0
                        paint.color = if (alt) highlight else shadow
                        paint.alpha = if (alt) 48 else 42
                        canvas.drawRect(x.toFloat(), y.toFloat(), (x + 3).toFloat(), (y + 3).toFloat(), paint)
                    }
                }
                paint.strokeWidth = 1f
                paint.color = highlight
                paint.alpha = 26
                for (x in 0 until TILE_SIZE step 6) {
                    canvas.drawLine(x.toFloat(), 0f, x.toFloat(), TILE_SIZE.toFloat(), paint)
                }
            }

            FabricWeave.POPLIN -> {
                // Ultra-fine horizontal plain weave with subtle silk-like sheen
                paint.strokeWidth = 1f
                for (y in 0 until TILE_SIZE step 3) {
                    paint.color = if ((y / 3) % 2 == 0) highlight else shadow
                    paint.alpha = 34
                    canvas.drawLine(0f, y.toFloat(), TILE_SIZE.toFloat(), y.toFloat(), paint)
                }
                for (x in 0 until TILE_SIZE step 5) {
                    paint.color = highlight
                    paint.alpha = 18
                    canvas.drawLine(x.toFloat(), 0f, x.toFloat(), TILE_SIZE.toFloat(), paint)
                }
            }

            FabricWeave.FLANNEL -> {
                // Brushed diagonal twill + authentic subtle woven windowpane/tartan plaid check
                paint.strokeWidth = 12f
                paint.color = deepShadow
                paint.alpha = 72
                canvas.drawLine(24f, 0f, 24f, TILE_SIZE.toFloat(), paint)
                canvas.drawLine(72f, 0f, 72f, TILE_SIZE.toFloat(), paint)
                canvas.drawLine(0f, 24f, TILE_SIZE.toFloat(), 24f, paint)
                canvas.drawLine(0f, 72f, TILE_SIZE.toFloat(), 72f, paint)

                paint.strokeWidth = 2f
                paint.color = accentThread
                paint.alpha = 88
                canvas.drawLine(48f, 0f, 48f, TILE_SIZE.toFloat(), paint)
                canvas.drawLine(0f, 48f, TILE_SIZE.toFloat(), 48f, paint)

                // Soft brushed nap diagonal fibers
                paint.strokeWidth = 1f
                for (i in -TILE_SIZE until TILE_SIZE * 2 step 3) {
                    paint.color = if (i % 6 == 0) highlight else shadow
                    paint.alpha = 26
                    canvas.drawLine(i.toFloat(), 0f, (i + TILE_SIZE).toFloat(), TILE_SIZE.toFloat(), paint)
                }
            }

            FabricWeave.DENIM -> {
                // Iconic 3x1 diagonal twill weave with pale weft slub flecks
                paint.strokeWidth = 1.6f
                for (i in -TILE_SIZE until TILE_SIZE * 2 step 4) {
                    paint.color = shadow
                    paint.alpha = 65
                    canvas.drawLine(i.toFloat(), 0f, (i + TILE_SIZE).toFloat(), TILE_SIZE.toFloat(), paint)
                    paint.color = accentThread
                    paint.alpha = 38
                    canvas.drawLine((i + 2).toFloat(), 0f, (i + 2 + TILE_SIZE).toFloat(), TILE_SIZE.toFloat(), paint)
                }
                // Subtle horizontal raw slub irregularities
                paint.strokeWidth = 1.2f
                for (s in 0 until 26) {
                    val x = ((s * 37) % TILE_SIZE).toFloat()
                    val y = ((s * 53) % TILE_SIZE).toFloat()
                    val len = 6f + (s % 10)
                    paint.color = accentThread
                    paint.alpha = 42
                    canvas.drawLine(x, y, x + len, y, paint)
                }
            }

            FabricWeave.KNIT -> {
                // Vertical interlocking merino/ribbed knit wales
                for (x in 0 until TILE_SIZE step 6) {
                    paint.strokeWidth = 2.6f
                    paint.color = highlight
                    paint.alpha = 48
                    canvas.drawLine(x.toFloat(), 0f, x.toFloat(), TILE_SIZE.toFloat(), paint)
                    paint.color = shadow
                    paint.alpha = 56
                    canvas.drawLine((x + 3).toFloat(), 0f, (x + 3).toFloat(), TILE_SIZE.toFloat(), paint)
                    // Fine horizontal chevron loop stitches
                    paint.strokeWidth = 1.1f
                    paint.color = shadow
                    paint.alpha = 40
                    for (y in 0 until TILE_SIZE step 6) {
                        canvas.drawLine(x.toFloat() - 1f, y.toFloat(), x.toFloat() + 1.8f, y.toFloat() + 2.5f, paint)
                        canvas.drawLine(x.toFloat() + 4.2f, y.toFloat(), x.toFloat() + 1.8f, y.toFloat() + 2.5f, paint)
                    }
                }
            }

            FabricWeave.WOOL -> {
                // Structured worsted herringbone weave
                val colW = 12
                paint.strokeWidth = 1.4f
                for (col in 0 until (TILE_SIZE / colW)) {
                    val startX = col * colW
                    val goRight = col % 2 == 0
                    for (y in -colW until TILE_SIZE + colW step 4) {
                        paint.color = if ((y / 4) % 2 == 0) highlight else deepShadow
                        paint.alpha = 46
                        if (goRight) {
                            canvas.drawLine(
                                startX.toFloat(),
                                y.toFloat(),
                                (startX + colW).toFloat(),
                                (y + colW).toFloat(),
                                paint,
                            )
                        } else {
                            canvas.drawLine(
                                (startX + colW).toFloat(),
                                y.toFloat(),
                                startX.toFloat(),
                                (y + colW).toFloat(),
                                paint,
                            )
                        }
                    }
                }
            }

            FabricWeave.TWILL -> {
                // Fine chino cotton diagonal twill
                paint.strokeWidth = 1.3f
                for (i in -TILE_SIZE until TILE_SIZE * 2 step 3) {
                    paint.color = if ((abs(i) / 3) % 2 == 0) highlight else shadow
                    paint.alpha = 36
                    canvas.drawLine(i.toFloat(), 0f, (i + TILE_SIZE).toFloat(), TILE_SIZE.toFloat(), paint)
                }
            }

            FabricWeave.LINEN -> {
                // Airy organic linen weave with variable slub threads
                paint.strokeWidth = 1.2f
                for (y in 0 until TILE_SIZE step 4) {
                    paint.color = if (y % 8 == 0) highlight else shadow
                    paint.alpha = 36
                    canvas.drawLine(0f, y.toFloat(), TILE_SIZE.toFloat(), y.toFloat(), paint)
                }
                for (x in 0 until TILE_SIZE step 5) {
                    paint.color = if (x % 10 == 0) highlight else shadow
                    paint.alpha = 32
                    canvas.drawLine(x.toFloat(), 0f, x.toFloat(), TILE_SIZE.toFloat(), paint)
                }
                for (i in 0 until 28) {
                    val x = ((i * 29) % TILE_SIZE).toFloat()
                    val y = ((i * 41) % TILE_SIZE).toFloat()
                    paint.strokeWidth = 1.8f
                    paint.color = if (i % 2 == 0) highlight else deepShadow
                    paint.alpha = 46
                    if (i % 3 == 0) {
                        canvas.drawLine(x, y, x + 12f, y, paint)
                    } else {
                        canvas.drawLine(x, y, x, y + 10f, paint)
                    }
                }
            }

            FabricWeave.FLEECE -> {
                // Soft French terry heather micro-grain
                for (i in 0 until 320) {
                    val px = (i * 59 + 17) % TILE_SIZE
                    val py = (i * 73 + 11) % TILE_SIZE
                    paint.color = if (i % 2 == 0) highlight else shadow
                    paint.alpha = 34 + (i % 24)
                    canvas.drawCircle(px.toFloat(), py.toFloat(), 1.1f + (i % 2) * 0.45f, paint)
                }
            }

            FabricWeave.JERSEY -> {
                // Ultra-fine smooth knit jersey cotton
                paint.strokeWidth = 1f
                for (y in 0 until TILE_SIZE step 2) {
                    paint.color = if ((y / 2) % 2 == 0) highlight else shadow
                    paint.alpha = 20
                    canvas.drawLine(0f, y.toFloat(), TILE_SIZE.toFloat(), y.toFloat(), paint)
                }
                for (i in 0 until 140) {
                    val px = (i * 31) % TILE_SIZE
                    val py = (i * 47) % TILE_SIZE
                    paint.color = if (i % 2 == 0) highlight else shadow
                    paint.alpha = 24
                    canvas.drawPoint(px.toFloat(), py.toFloat(), paint)
                }
            }

            FabricWeave.LEATHER -> {
                // Minimalist pebbled calfskin micro-grain
                for (i in 0 until 210) {
                    val px = (i * 43 + (sin(i.toDouble()) * 7).toInt()) % TILE_SIZE
                    val py = (i * 61) % TILE_SIZE
                    val safeX = if (px < 0) px + TILE_SIZE else px
                    val safeY = if (py < 0) py + TILE_SIZE else py
                    paint.color = shadow
                    paint.alpha = 34
                    canvas.drawCircle(safeX.toFloat() + 1f, safeY.toFloat() + 1f, 2.2f, paint)
                    paint.color = highlight
                    paint.alpha = 30
                    canvas.drawCircle(safeX.toFloat(), safeY.toFloat(), 1.9f, paint)
                }
            }
        }

        // Subtle organic micro-noise overlay for zero flat-plastic appearance
        for (i in 0 until 180) {
            val nx = (i * 37 + 13) % TILE_SIZE
            val ny = (i * 67 + 29) % TILE_SIZE
            paint.color = if (i % 2 == 0) AndroidColor.WHITE else AndroidColor.BLACK
            paint.alpha = 11
            canvas.drawPoint(nx.toFloat(), ny.toFloat(), paint)
        }

        val imageBitmap = bitmap.asImageBitmap()
        cache.put(key, imageBitmap)
        return imageBitmap
    }
}
