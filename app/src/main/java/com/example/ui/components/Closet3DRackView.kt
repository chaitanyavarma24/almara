package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FlipCameraAndroid
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.example.data.local.ClothingItemEntity
import com.example.data.model.ClothingStatus
import com.example.data.model.FormalityLevel
import com.example.data.repository.formatEpochMillisShort
import com.example.ui.theme.LocalWardrobeColors
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.absoluteValue

/**
 * Interactive 3D scrolling closet rack powered by HorizontalPager + graphicsLayer perspective
 * transforms. Items hang sideways along a brushed-titanium overhead rail and swing forward
 * into center stage as the user scrolls, with 180-degree 3D flip-to-inspect garment tags.
 */
@Composable
fun Closet3DRackView(
    items: List<ClothingItemEntity>,
    onOpenItemDetail: (String) -> Unit,
    onToggleFavorite: (ClothingItemEntity) -> Unit,
    onMarkWorn: (ClothingItemEntity) -> Unit,
    onSendToLaundry: (ClothingItemEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { items.size })
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    var flippedItemId by remember { mutableStateOf<String?>(null) }
    var drapePhotoIn3D by remember { mutableStateOf(true) }
    var extraction by remember { mutableStateOf<GarmentExtraction?>(null) }
    var isLifted by remember { mutableStateOf(false) }
    val garmentCoordinates = remember { mutableMapOf<String, LayoutCoordinates>() }

    // Reset flip card whenever active garment scrolls away
    LaunchedEffect(pagerState.currentPage) {
        val currentId = items.getOrNull(pagerState.currentPage)?.id
        if (flippedItemId != currentId) {
            flippedItemId = null
        }
    }

    val activeItem = items.getOrNull(pagerState.currentPage.coerceIn(0, items.lastIndex)) ?: items.first()
    val activeStatus = ClothingStatus.fromRaw(activeItem.status)
    val activeWeave = remember(activeItem.fabric, activeItem.subcategory, activeItem.name) {
        FabricWeave.infer(activeItem.fabric, activeItem.subcategory, activeItem.name)
    }
    val railHighlight = Color(0xFFE4ECF4)
    val railMid = Color(0xFF8394A6)
    val railDark = Color(0xFF28313C)
    val spotlightColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 3D Stage Box with overhead spotlight & brushed-titanium rail
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(344.dp),
        ) {
            val pageWidth = 228.dp
            val sidePadding = ((maxWidth - pageWidth) / 2f).coerceAtLeast(0.dp)

            // Atmospheric dressing-room lighting cone & floor reflection
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Overhead cool silver-blue spotlight cone
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            spotlightColor.copy(alpha = 0.22f),
                            spotlightColor.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                        center = Offset(w / 2f, h * 0.06f),
                        radius = w * 0.65f,
                    ),
                    size = size,
                )

                // Soft dressing-room floor line & shadow reflection
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.26f),
                            Color.Transparent,
                        ),
                        startY = h * 0.84f,
                        endY = h,
                    ),
                    topLeft = Offset(0f, h * 0.84f),
                    size = Size(w, h * 0.16f),
                )

                // Side wall brackets supporting the rail
                val railY = h * 0.072f
                drawRect(
                    brush = Brush.verticalGradient(listOf(railHighlight, railDark)),
                    topLeft = Offset(0f, railY - 12f),
                    size = Size(22f, 38f),
                )
                drawRect(
                    brush = Brush.verticalGradient(listOf(railHighlight, railDark)),
                    topLeft = Offset(w - 22f, railY - 12f),
                    size = Size(22f, 38f),
                )

                // Brushed-titanium horizontal hanging rail
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to railDark,
                            0.28f to railHighlight,
                            0.62f to railMid,
                            1.0f to railDark,
                        ),
                        startY = railY,
                        endY = railY + 18f,
                    ),
                    topLeft = Offset(0f, railY),
                    size = Size(w, 18f),
                )
            }

            // 3D Perspective Scrolling Rack Pager
            HorizontalPager(
                state = pagerState,
                pageSize = PageSize.Fixed(pageWidth),
                contentPadding = PaddingValues(horizontal = sidePadding),
                pageSpacing = (-32).dp,
                beyondViewportPageCount = 3,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 18.dp)
                    .testTag("closet_3d_rack_pager"),
            ) { page ->
                val item = items[page]
                val rawOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                val absOffset = rawOffset.absoluteValue.coerceIn(0f, 3f)
                val isCentered = absOffset < 0.25f
                val isFlipped = flippedItemId == item.id && isCentered

                val flipAngle by animateFloatAsState(
                    targetValue = if (isFlipped) 180f else 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "garment_flip",
                )

                // Sideways angle on rack (like real hanging garments rotated along a rod)
                val rackRotationY = (rawOffset * 48f).coerceIn(-68f, 68f)
                // Gentle pendulum swing tied to scroll offset fraction
                val swingZ = (pagerState.currentPageOffsetFraction * 7.5f).coerceIn(-6f, 6f) * (1f - absOffset * 0.25f).coerceAtLeast(0.2f)
                val scale = lerp(1.0f, 0.72f, (absOffset / 1.8f).coerceIn(0f, 1f))
                val alphaVal = lerp(1.0f, 0.42f, (absOffset / 2.2f).coerceIn(0f, 1f))
                val translateX = rawOffset * -28f

                Box(
                    modifier = Modifier
                        .zIndex(10f - absOffset)
                        .fillMaxSize()
                        .graphicsLayer {
                            cameraDistance = 16f * density
                            transformOrigin = TransformOrigin(0.5f, 0.04f)
                            scaleX = scale
                            scaleY = scale
                            alpha = alphaVal
                            rotationY = rackRotationY + flipAngle
                            rotationZ = if (isFlipped) 0f else swingZ
                            translationX = translateX
                        }
                        .clickable {
                            if (!isCentered) {
                                scope.launch { pagerState.animateScrollToPage(page) }
                            } else if (isFlipped) {
                                flippedItemId = null
                            } else if (extraction == null && !pagerState.isScrollInProgress) {
                                val coordinates = garmentCoordinates[item.id]
                                if (coordinates != null && coordinates.isAttached) {
                                    isLifted = false
                                    extraction = GarmentExtraction(
                                        itemId = item.id,
                                        source = Rect(coordinates.positionOnScreen(), coordinates.size.toSize()),
                                    )
                                }
                            }
                        },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    if (flipAngle <= 90f) {
                        // Front Face: 3D Hanger + Textured Fabric Weave or Photo-Draped Silhouette
                        GarmentRackVisual(
                            imagePath = item.imagePath,
                            categoryGroup = item.categoryGroup,
                            subcategory = item.subcategory,
                            colorName = item.color,
                            contentDescription = item.name,
                            fabric = item.fabric,
                            itemName = item.name,
                            drapePhotoIn3D = drapePhotoIn3D,
                            lightShift = (rawOffset * 0.42f).coerceIn(-0.45f, 0.45f),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 12.dp)
                                .onGloballyPositioned { garmentCoordinates[item.id] = it }
                                // The rack copy is hidden while the garment is out.
                                .alpha(if (isLifted && extraction?.itemId == item.id) 0f else 1f),
                        )
                    } else {
                        // Back Face (flipped 180°): Luxury Spec Tag Card
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 42.dp, start = 14.dp, end = 14.dp, bottom = 28.dp)
                                .graphicsLayer { rotationY = 180f },
                        ) {
                            GlassSurfaceCard(
                                modifier = Modifier.fillMaxSize(),
                                cornerRadius = 20.dp,
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(
                                            text = "SPEC TAG · ${item.id.take(6).uppercase()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                item.brand.takeIf { it.isNotBlank() },
                                                item.size.takeIf { it.isNotBlank() }?.let { "Size $it" },
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (item.fabric.isNotBlank()) SpecLine("Fabric", item.fabric)
                                        SpecLine("Formality", FormalityLevel.fromRaw(item.formality).label)
                                        SpecLine("Wears / Wash", "${item.wearCount}× / ${item.laundryCount}×")
                                        SpecLine("Last Worn", formatEpochMillisShort(item.lastWornEpochMillis))
                                        if (item.price != null && item.wearCount > 0) {
                                            SpecLine(
                                                "Cost / Wear",
                                                String.format(Locale.getDefault(), "%.2f", item.price / item.wearCount),
                                            )
                                        }
                                        if (item.careInstructions.isNotBlank()) {
                                            Text(
                                                text = item.careInstructions,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Scroll hint & rail index dots indicator
        Text(
            text = "${pagerState.currentPage + 1} / ${items.size}  ·  Swipe rail · Tap to take out",
            style = MaterialTheme.typography.labelMedium,
            color = LocalWardrobeColors.current.subtleText,
        )

        Spacer(Modifier.height(10.dp))

        // Active Garment Spotlight Console Card
        GlassSurfaceCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            cornerRadius = 22.dp,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeItem.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = listOfNotNull(
                                activeItem.subcategory,
                                activeItem.color.takeIf { it.isNotBlank() },
                                activeItem.brand.takeIf { it.isNotBlank() },
                                if (activeItem.quantity > 1) "Qty ${activeItem.quantity}" else null,
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                flippedItemId = if (flippedItemId == activeItem.id) null else activeItem.id
                            },
                            modifier = Modifier.testTag("rack_flip_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FlipCameraAndroid,
                                contentDescription = "Flip garment spec tag",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(onClick = { onToggleFavorite(activeItem) }) {
                            Icon(
                                imageVector = if (activeItem.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Toggle favorite",
                                tint = if (activeItem.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StatusPill(status = activeStatus)
                    if (!activeItem.imagePath.isNullOrBlank()) {
                        FilterChip(
                            selected = drapePhotoIn3D,
                            onClick = { drapePhotoIn3D = !drapePhotoIn3D },
                            label = {
                                Text(
                                    if (drapePhotoIn3D) "3D Drape" else "Full Photo",
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            modifier = Modifier.testTag("rack_drape_toggle"),
                        )
                    } else {
                        Text(
                            text = "${activeWeave.label} · ${activeItem.wearCount}w",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { onMarkWorn(activeItem) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.weight(1f).testTag("rack_mark_worn"),
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Wear", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onSendToLaundry(activeItem) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.LocalLaundryService, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Wash", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onOpenItemDetail(activeItem.id) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f).testTag("rack_open_detail"),
                    ) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Profile", maxLines = 1)
                    }
                }
            }
        }
    }

    extraction?.let { active ->
        val item = items.firstOrNull { it.id == active.itemId }
        if (item == null) {
            extraction = null
        } else {
            GarmentExtractionOverlay(
                item = item,
                source = active.source,
                drapePhotoIn3D = drapePhotoIn3D,
                onLiftedChange = { isLifted = it },
                onDismissed = { extraction = null },
            )
        }
    }
}

@Composable
private fun SpecLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
