package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.DryCleaning
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.ClothingItemEntity
import com.example.data.model.CategoryGroup
import com.example.data.model.ClothingStatus
import com.example.data.model.WardrobeColorPalette
import com.example.ui.theme.LocalWardrobeColors
import java.io.File

@Composable
fun statusAccentColor(status: ClothingStatus): Color {
    val ext = LocalWardrobeColors.current
    return when (status) {
        ClothingStatus.AVAILABLE -> ext.statusAvailable
        ClothingStatus.RESERVED -> ext.statusReserved
        ClothingStatus.WORN -> ext.statusWorn
        ClothingStatus.LAUNDRY_BASKET -> ext.statusLaundry
        ClothingStatus.WASHING -> ext.statusWashing
        ClothingStatus.DRYING -> ext.statusDrying
        ClothingStatus.IRONING -> ext.statusIroning
        ClothingStatus.READY_TO_STORE -> ext.statusReady
        ClothingStatus.DAMAGED -> ext.statusDamaged
        ClothingStatus.ARCHIVED -> ext.statusArchived
    }
}

fun categoryIcon(group: String): ImageVector = when (CategoryGroup.fromRaw(group)) {
    CategoryGroup.TOPS -> Icons.Outlined.Checkroom
    CategoryGroup.BOTTOMS -> Icons.Outlined.Layers
    CategoryGroup.INNERWEAR -> Icons.Outlined.DryCleaning
    CategoryGroup.ESSENTIALS -> Icons.Outlined.Inventory2
    CategoryGroup.OTHER -> Icons.Outlined.Watch
}

@Composable
fun GlassSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 20.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = LocalWardrobeColors.current.hairlineBorder,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier,
        ),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 1.dp,
        content = content,
    )
}

@Composable
fun StatusPill(
    status: ClothingStatus,
    modifier: Modifier = Modifier,
) {
    val color = statusAccentColor(status)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailingActionLabel: String? = null,
    onTrailingClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (trailingActionLabel != null && onTrailingClick != null) {
            Text(
                text = trailingActionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onTrailingClick)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
fun GarmentThumbnail(
    imagePath: String?,
    categoryGroup: String,
    colorName: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    subcategory: String = "",
    fabric: String = "",
) {
    val fileExists = !imagePath.isNullOrBlank() && File(imagePath).exists()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (fileExists) {
            AsyncImage(
                model = File(imagePath),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val baseColor = if (colorName.isNotBlank()) {
                Color(WardrobeColorPalette.hexForName(colorName))
            } else {
                MaterialTheme.colorScheme.primary
            }
            val weave = FabricWeave.infer(fabric, subcategory, contentDescription)
            val tile = FabricTextureEngine.getWeaveTile(baseColor, weave)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated)),
                        size = size,
                        alpha = 0.55f,
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.42f),
                            ),
                        ),
                        size = size,
                    )
                }
                Icon(
                    imageVector = categoryIcon(categoryGroup),
                    contentDescription = contentDescription,
                    tint = Color.White.copy(alpha = 0.90f),
                    modifier = Modifier.size(30.dp),
                )
            }
        }
    }
}

@Composable
fun BundledHeroArt(
    drawableRes: Int,
    contentDescription: String,
    aspectRatio: Float,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(drawableRes)
    } else {
        null
    }
    AsyncImage(
        model = drawableRes,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio),
    )
}

@Composable
fun GarmentGridCard(
    item: ClothingItemEntity,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
) {
    val status = ClothingStatus.fromRaw(item.status)
    val border = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        LocalWardrobeColors.current.hairlineBorder
    }

    GlassSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        borderColor = border,
        containerColor = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.92f),
            ) {
                GarmentThumbnail(
                    imagePath = item.imagePath,
                    categoryGroup = item.categoryGroup,
                    colorName = item.color,
                    contentDescription = item.name,
                    subcategory = item.subcategory,
                    fabric = item.fabric,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 14.dp,
                )
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Icon(
                        imageVector = if (item.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (item.isFavorite) "Remove favorite" else "Add favorite",
                        tint = if (item.isFavorite) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (item.quantity > 1) {
                    Surface(
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp),
                    ) {
                        Text(
                            text = "×${item.quantity}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = buildString {
                    append(item.subcategory)
                    if (item.color.isNotBlank()) append(" · ").append(item.color)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                StatusPill(status = status, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${item.wearCount}w",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = LocalWardrobeColors.current.subtleText,
                )
            }
        }
    }
}

@Composable
fun GarmentListRow(
    item: ClothingItemEntity,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
) {
    val status = ClothingStatus.fromRaw(item.status)
    GlassSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        borderColor = if (isSelected) MaterialTheme.colorScheme.primary else LocalWardrobeColors.current.hairlineBorder,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GarmentThumbnail(
                imagePath = item.imagePath,
                categoryGroup = item.categoryGroup,
                colorName = item.color,
                contentDescription = item.name,
                subcategory = item.subcategory,
                fabric = item.fabric,
                modifier = Modifier.size(62.dp),
                cornerRadius = 12.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (item.quantity > 1) "${item.name} (×${item.quantity})" else item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = listOfNotNull(
                        item.subcategory,
                        item.brand.takeIf { it.isNotBlank() },
                        item.color.takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                StatusPill(status = status)
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (item.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (item.isFavorite) "Remove favorite" else "Add favorite",
                    tint = if (item.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
