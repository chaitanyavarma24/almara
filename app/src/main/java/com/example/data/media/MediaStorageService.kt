package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.min

private const val TAG = "MediaStorageService"
private const val MAX_IMAGE_BYTES = 12 * 1024 * 1024 // 12 MB safety cap
private const val MAX_HTML_BYTES = 512 * 1024 // 512 KB metadata cap
private const val MAX_OUTPUT_DIMENSION = 1280

/**
 * Clean abstraction for cloud photo storage.
 * Firebase Storage is not auto-provisioned in this environment; photos remain private on-device.
 */
interface CloudMediaStorageAdapter {
    val isConfigured: Boolean
    val statusMessage: String
}

class LocalOnlyCloudMediaAdapter : CloudMediaStorageAdapter {
    override val isConfigured: Boolean = false
    override val statusMessage: String =
        "Firebase Storage is not provisioned here. Photos are stored privately inside app-internal storage."
}

enum class CropAspect(val label: String) {
    ORIGINAL("Original"),
    PORTRAIT_4_5("4:5 Portrait"),
    SQUARE("1:1 Square"),
}

data class ExtractedProductInfo(
    val sourceUrl: String,
    val title: String?,
    val imageUrl: String?,
    val brand: String?,
    val price: Double?,
    val colorHint: String?,
    val fabricHint: String? = null,
    val categoryGroupHint: String? = null,
    val subcategoryHint: String? = null,
    val localImagePath: String?,
)

sealed interface UrlImportResult {
    data class DirectImage(val localImagePath: String, val sourceUrl: String) : UrlImportResult
    data class ProductPage(val info: ExtractedProductInfo) : UrlImportResult
    data class Error(val message: String, val canFallbackManually: Boolean = true) : UrlImportResult
}

class MediaStorageService(private val context: Context) {
    val cloudAdapter: CloudMediaStorageAdapter = LocalOnlyCloudMediaAdapter()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private fun imagesDir(): File = File(context.filesDir, "wardrobe_images").apply {
        if (!exists()) mkdirs()
    }

    private fun cameraCacheDir(): File = File(context.cacheDir, "camera_cache").apply {
        if (!exists()) mkdirs()
    }

    fun createCameraCaptureTarget(): Pair<File, Uri> {
        val file = File(cameraCacheDir(), "capture_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        return file to uri
    }

    suspend fun loadBitmapFromUri(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_OUTPUT_DIMENSION)
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap from URI: $uri", e)
            null
        }
    }

    suspend fun loadBitmapFromFile(path: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val file = File(path)
            if (!file.exists()) return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_OUTPUT_DIMENSION)
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load bitmap from path: $path", e)
            null
        }
    }

    fun transformBitmap(
        source: Bitmap,
        rotationDegrees: Float,
        cropAspect: CropAspect,
        isolateBackground: Boolean,
    ): Bitmap {
        val rotated = if (rotationDegrees % 360f != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        } else {
            source
        }

        val cropped = when (cropAspect) {
            CropAspect.ORIGINAL -> rotated
            CropAspect.SQUARE -> {
                val side = min(rotated.width, rotated.height)
                val x = (rotated.width - side) / 2
                val y = (rotated.height - side) / 2
                Bitmap.createBitmap(rotated, x, y, side, side)
            }
            CropAspect.PORTRAIT_4_5 -> {
                val targetRatio = 4f / 5f
                val currentRatio = rotated.width.toFloat() / rotated.height.toFloat()
                if (currentRatio > targetRatio) {
                    val newW = (rotated.height * targetRatio).toInt().coerceAtLeast(1)
                    val x = (rotated.width - newW) / 2
                    Bitmap.createBitmap(rotated, x, 0, newW, rotated.height)
                } else {
                    val newH = (rotated.width / targetRatio).toInt().coerceAtLeast(1)
                    val y = (rotated.height - newH) / 2
                    Bitmap.createBitmap(rotated, 0, y, rotated.width, newH)
                }
            }
        }

        val scaled = scaleDownIfNeeded(cropped, MAX_OUTPUT_DIMENSION)
        return if (isolateBackground) applySimpleStudioBackdrop(scaled) else scaled
    }

    /**
     * Border-connected flood-fill background removal so flat studio walls/backdrops become
     * truly transparent WITHOUT erasing interior regions of the garment (e.g., white shirts).
     */
    private fun applySimpleStudioBackdrop(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val mutable = src.copy(Bitmap.Config.ARGB_8888, true)
        val pixels = IntArray(w * h)
        mutable.getPixels(pixels, 0, w, 0, 0, w, h)

        val borderSamples = mutableListOf<Int>()
        for (x in 0 until w step maxOf(1, w / 24)) {
            borderSamples.add(pixels[x])
            borderSamples.add(pixels[(h - 1) * w + x])
        }
        for (y in 0 until h step maxOf(1, h / 24)) {
            borderSamples.add(pixels[y * w])
            borderSamples.add(pixels[y * w + (w - 1)])
        }
        val avgR = borderSamples.map { Color.red(it) }.average().toInt()
        val avgG = borderSamples.map { Color.green(it) }.average().toInt()
        val avgB = borderSamples.map { Color.blue(it) }.average().toInt()
        val threshold = 40

        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        fun isBgLike(p: Int): Boolean {
            val dr = abs(Color.red(p) - avgR)
            val dg = abs(Color.green(p) - avgG)
            val db = abs(Color.blue(p) - avgB)
            return dr < threshold && dg < threshold && db < threshold && (dr + dg + db < threshold * 2 + 12)
        }

        fun enqueue(x: Int, y: Int) {
            if (x < 0 || x >= w || y < 0 || y >= h) return
            val idx = y * w + x
            if (!visited[idx] && isBgLike(pixels[idx])) {
                visited[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until w) {
            enqueue(x, 0)
            enqueue(x, h - 1)
        }
        for (y in 0 until h) {
            enqueue(0, y)
            enqueue(w - 1, y)
        }

        while (head < tail) {
            val idx = queue[head++]
            pixels[idx] = Color.TRANSPARENT
            val x = idx % w
            val y = idx / w
            enqueue(x + 1, y)
            enqueue(x - 1, y)
            enqueue(x, y + 1)
            enqueue(x, y - 1)
        }

        mutable.setPixels(pixels, 0, w, 0, 0, w, h)
        return mutable
    }

    suspend fun saveBitmapPrivately(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val scaled = scaleDownIfNeeded(bitmap, MAX_OUTPUT_DIMENSION)
        val preserveAlpha = scaled.hasAlpha()
        val ext = if (preserveAlpha) "png" else "jpg"
        val format = if (preserveAlpha) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val quality = if (preserveAlpha) 100 else 88
        val file = File(imagesDir(), "garment_${UUID.randomUUID()}.$ext")
        FileOutputStream(file).use { out ->
            scaled.compress(format, quality, out)
            out.flush()
        }
        file.absolutePath
    }

    fun deleteLocalImage(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val file = File(path)
            if (file.exists() && file.canonicalPath.startsWith(imagesDir().canonicalPath)) {
                file.delete()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to delete local garment image: $path", e)
        }
    }

    fun clearAllLocalImages() {
        try {
            imagesDir().listFiles()?.forEach { it.delete() }
            cameraCacheDir().listFiles()?.forEach { it.delete() }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to clear local images", e)
        }
    }

    suspend fun importFromUrl(rawUrl: String): UrlImportResult = withContext(Dispatchers.IO) {
        val cleaned = rawUrl.trim()
        val parsedUri = try {
            URI(cleaned)
        } catch (_: Exception) {
            return@withContext UrlImportResult.Error("Please paste a valid https:// URL.")
        }
        if (parsedUri.scheme?.lowercase() != "https") {
            return@withContext UrlImportResult.Error("Only secure https:// links are allowed.")
        }
        if (parsedUri.host.isNullOrBlank()) {
            return@withContext UrlImportResult.Error("The link does not contain a valid host name.")
        }

        try {
            val request = Request.Builder()
                .url(cleaned)
                .header("User-Agent", "Mozilla/5.0 (Android) WardrobeOS/1.0")
                .header("Accept", "image/*,text/html;q=0.9")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext UrlImportResult.Error(
                        "The site returned HTTP ${response.code}. It may restrict automated access—please upload the image or enter details manually.",
                    )
                }
                val contentType = response.header("Content-Type").orEmpty().lowercase()
                val body = response.body
                    ?: return@withContext UrlImportResult.Error("No content received from this link.")

                if (contentType.startsWith("image/") || looksLikeImageUrl(cleaned)) {
                    val bytes = readBoundedBytes(body.byteStream(), MAX_IMAGE_BYTES)
                        ?: return@withContext UrlImportResult.Error("Image exceeds the 12 MB safety limit.")
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: return@withContext UrlImportResult.Error("Could not decode image data from this link.")
                    val path = saveBitmapPrivately(bitmap)
                    return@withContext UrlImportResult.DirectImage(path, cleaned)
                }

                if (contentType.contains("text/html") || contentType.isBlank()) {
                    val htmlBytes = readBoundedBytes(body.byteStream(), MAX_HTML_BYTES)
                        ?: return@withContext UrlImportResult.Error(
                            "This page is too large to parse safely. Please save the image and upload it from your gallery.",
                        )
                    val html = htmlBytes.toString(Charsets.UTF_8)
                    val jsonLd = extractJsonLdProduct(html)
                    val title = jsonLd.title
                        ?: extractMeta(html, "og:title")
                        ?: extractMeta(html, "twitter:title")
                        ?: extractTitleTag(html)
                    val imageUrl = jsonLd.imageUrl
                        ?: extractMeta(html, "og:image")
                        ?: extractMeta(html, "twitter:image")
                    val brand = jsonLd.brand
                        ?: extractMeta(html, "product:brand")
                        ?: extractMeta(html, "og:site_name")
                    val priceRaw = jsonLd.priceRaw
                        ?: extractMeta(html, "product:price:amount")
                        ?: extractMeta(html, "og:price:amount")
                    val price = priceRaw?.replace(",", "")?.toDoubleOrNull()
                    val colorHint = jsonLd.color ?: extractMeta(html, "product:color")
                    val fabricHint = jsonLd.material ?: inferFabricFromText(title.orEmpty())
                    val (groupHint, subHint) = inferCategoryFromText(title.orEmpty())

                    if (title.isNullOrBlank() && imageUrl.isNullOrBlank()) {
                        return@withContext UrlImportResult.Error(
                            "No readable product metadata was exposed by this site. Please upload a screenshot/photo or enter details manually.",
                        )
                    }

                    val absoluteImgUrl = resolveHttpsUrl(cleaned, imageUrl)
                    val localImg = absoluteImgUrl?.let { downloadImageSilently(it) }
                    return@withContext UrlImportResult.ProductPage(
                        ExtractedProductInfo(
                            sourceUrl = cleaned,
                            title = title?.trim()?.take(120),
                            imageUrl = absoluteImgUrl,
                            brand = brand?.trim()?.take(60),
                            price = price,
                            colorHint = colorHint?.trim()?.take(40),
                            fabricHint = fabricHint,
                            categoryGroupHint = groupHint,
                            subcategoryHint = subHint,
                            localImagePath = localImg,
                        ),
                    )
                }

                UrlImportResult.Error(
                    "Unsupported content type ($contentType). Please paste a direct image URL or upload the photo.",
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "URL import failed for $cleaned", e)
            UrlImportResult.Error(
                "Couldn't fetch this link (${e.localizedMessage ?: "network error"}). Upload the product photo or enter details manually.",
            )
        }
    }

    private fun downloadImageSilently(url: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Android) WardrobeOS/1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body ?: return null
                val bytes = readBoundedBytes(body.byteStream(), MAX_IMAGE_BYTES) ?: return null
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                val scaled = scaleDownIfNeeded(bmp, MAX_OUTPUT_DIMENSION)
                val file = File(imagesDir(), "garment_${UUID.randomUUID()}.jpg")
                FileOutputStream(file).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
                    out.flush()
                }
                file.absolutePath
            }
        } catch (e: Exception) {
            Log.w(TAG, "Silent product image download failed: $url", e)
            null
        }
    }

    private fun resolveHttpsUrl(baseUrl: String, maybeRelative: String?): String? {
        if (maybeRelative.isNullOrBlank()) return null
        val trimmed = maybeRelative.trim()
        val normalized = if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
        return try {
            val resolved = URI(baseUrl).resolve(normalized).toString()
            if (resolved.startsWith("https://", ignoreCase = true)) resolved else null
        } catch (_: Exception) {
            null
        }
    }

    private data class JsonLdProduct(
        val title: String? = null,
        val imageUrl: String? = null,
        val brand: String? = null,
        val priceRaw: String? = null,
        val color: String? = null,
        val material: String? = null,
    )

    private fun extractJsonLdProduct(html: String): JsonLdProduct {
        val scriptRegex = Regex(
            """<script[^>]*type\s*=\s*["']application/ld\+json["'][^>]*>([\s\S]*?)</script>""",
            RegexOption.IGNORE_CASE,
        )
        for (match in scriptRegex.findAll(html)) {
            val raw = match.groupValues.getOrNull(1)?.trim() ?: continue
            if (!raw.contains("Product", ignoreCase = true)) continue
            try {
                val obj = parseProductJsonObject(org.json.JSONTokener(raw).nextValue()) ?: continue
                val img = when (val imageNode = obj.opt("image")) {
                    is String -> imageNode
                    is org.json.JSONArray -> imageNode.optString(0).takeIf { it.isNotBlank() }
                    is org.json.JSONObject -> imageNode.optString("url").takeIf { it.isNotBlank() }
                    else -> null
                }
                val brand = when (val brandNode = obj.opt("brand")) {
                    is String -> brandNode
                    is org.json.JSONObject -> brandNode.optString("name").takeIf { it.isNotBlank() }
                    else -> null
                }
                val offersNode = obj.opt("offers")
                val priceRaw = when (offersNode) {
                    is org.json.JSONObject -> offersNode.optString("price").takeIf { it.isNotBlank() }
                    is org.json.JSONArray -> offersNode.optJSONObject(0)?.optString("price")?.takeIf { it.isNotBlank() }
                    else -> null
                }
                return JsonLdProduct(
                    title = obj.optString("name").takeIf { it.isNotBlank() },
                    imageUrl = img,
                    brand = brand,
                    priceRaw = priceRaw,
                    color = obj.optString("color").takeIf { it.isNotBlank() },
                    material = obj.optString("material").takeIf { it.isNotBlank() },
                )
            } catch (_: Exception) {
                // Ignore malformed JSON-LD blocks
            }
        }
        return JsonLdProduct()
    }

    private fun parseProductJsonObject(node: Any?): org.json.JSONObject? {
        return when (node) {
            is org.json.JSONObject -> {
                if (node.optString("@type").contains("Product", ignoreCase = true)) {
                    node
                } else {
                    val graph = node.optJSONArray("@graph")
                    if (graph != null) parseProductJsonObject(graph) else null
                }
            }
            is org.json.JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = parseProductJsonObject(node.opt(i))
                    if (found != null) return found
                }
                null
            }
            else -> null
        }
    }

    private fun inferFabricFromText(title: String): String? {
        val t = title.lowercase()
        return when {
            t.contains("linen") -> "Linen"
            t.contains("flannel") -> "Brushed Flannel"
            t.contains("oxford") -> "Oxford Cotton"
            t.contains("poplin") -> "Cotton Poplin"
            t.contains("selvedge") || t.contains("denim") -> "Denim"
            t.contains("merino") -> "Merino Wool"
            t.contains("cashmere") -> "Cashmere"
            t.contains("twill") -> "Cotton Twill"
            t.contains("cotton") -> "Cotton"
            t.contains("wool") -> "Wool"
            else -> null
        }
    }

    private fun inferCategoryFromText(title: String): Pair<String?, String?> {
        val t = title.lowercase()
        return when {
            t.contains("t-shirt") || t.contains("tee") -> "TOPS" to "T-shirts"
            t.contains("polo") -> "TOPS" to "Polo shirts"
            t.contains("shirt") -> "TOPS" to "Shirts"
            t.contains("jean") || t.contains("denim") -> "BOTTOMS" to "Jeans"
            t.contains("trouser") || t.contains("chino") || t.contains("pant") -> "BOTTOMS" to "Trousers"
            t.contains("short") -> "BOTTOMS" to "Shorts"
            t.contains("jogger") -> "BOTTOMS" to "Joggers"
            t.contains("hoodie") -> "OTHER" to "Hoodies"
            t.contains("sweater") || t.contains("pullover") || t.contains("knit") -> "OTHER" to "Sweaters"
            t.contains("jacket") || t.contains("blazer") || t.contains("coat") -> "OTHER" to "Jackets"
            t.contains("sneaker") || t.contains("shoe") || t.contains("boot") -> "OTHER" to "Footwear"
            else -> null to null
        }
    }

    private fun looksLikeImageUrl(url: String): Boolean {
        val path = url.substringBefore('?').lowercase()
        return path.endsWith(".jpg") || path.endsWith(".jpeg") ||
            path.endsWith(".png") || path.endsWith(".webp")
    }

    private fun extractMeta(html: String, propertyName: String): String? {
        val escaped = Regex.escape(propertyName)
        val pattern1 = Regex(
            """<meta[^>]+(?:property|name)\s*=\s*["']$escaped["'][^>]+content\s*=\s*["']([^"']+)["']""",
            RegexOption.IGNORE_CASE,
        )
        val pattern2 = Regex(
            """<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]+(?:property|name)\s*=\s*["']$escaped["']""",
            RegexOption.IGNORE_CASE,
        )
        val raw = pattern1.find(html)?.groupValues?.getOrNull(1)
            ?: pattern2.find(html)?.groupValues?.getOrNull(1)
        return raw?.let { decodeHtmlEntities(it) }
    }

    private fun extractTitleTag(html: String): String? {
        val match = Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE).find(html)
        return match?.groupValues?.getOrNull(1)?.let { decodeHtmlEntities(it) }
    }

    private fun decodeHtmlEntities(input: String): String =
        input.replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()

    private fun readBoundedBytes(stream: java.io.InputStream, maxBytes: Int): ByteArray? {
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        var total = 0
        while (true) {
            val read = stream.read(chunk)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray()
    }

    private fun computeInSampleSize(width: Int, height: Int, reqSize: Int): Int {
        var inSampleSize = 1
        while (width / inSampleSize > reqSize * 2 || height / inSampleSize > reqSize * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxDim) return src
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }
}
