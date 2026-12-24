package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.data.model.ProductCategory
import java.io.File

fun categoryIcon(category: String): ImageVector = when (ProductCategory.fromKey(category)) {
    ProductCategory.FOOD_DRINKS -> Icons.Outlined.Restaurant
    ProductCategory.GROCERIES -> Icons.Outlined.LocalGroceryStore
    ProductCategory.FASHION -> Icons.Outlined.Checkroom
    ProductCategory.ELECTRONICS -> Icons.Outlined.Devices
    ProductCategory.HEALTH_BEAUTY -> Icons.Outlined.Spa
    ProductCategory.HOME_HARDWARE -> Icons.Outlined.Handyman
    ProductCategory.EGGS -> Icons.Outlined.Egg
    ProductCategory.AGRICULTURE, ProductCategory.BROILER_LIVE, ProductCategory.BROILER_DRESSED,
    ProductCategory.SASSO_LIVE, ProductCategory.SASSO_DRESSED -> Icons.Outlined.Agriculture
    ProductCategory.SERVICES -> Icons.Outlined.HomeRepairService
    ProductCategory.GENERAL, ProductCategory.OTHER -> Icons.Outlined.Inventory2
    null -> Icons.Outlined.Sell // a category the business created itself
}

private val Blue = Color(0xFF4B8DFF)
private val Amber = Color(0xFFF0A020)
private val Orange = Color(0xFFFF7A4D)
private val Violet = Color(0xFF7C62F5)
private val Green = Color(0xFF2FB583)
private val Pink = Color(0xFFE0669A)
private val ringColors = listOf(Violet, Blue, Green, Amber, Orange, Pink)

/** Colour of the ring around a product, by category. */
fun categoryColor(category: String): Color = when (ProductCategory.fromKey(category)) {
    ProductCategory.FOOD_DRINKS -> Blue
    ProductCategory.GROCERIES -> Amber
    ProductCategory.ELECTRONICS, ProductCategory.HOME_HARDWARE -> Orange
    ProductCategory.SERVICES -> Violet
    ProductCategory.FASHION, ProductCategory.HEALTH_BEAUTY -> Pink
    ProductCategory.AGRICULTURE, ProductCategory.EGGS, ProductCategory.BROILER_LIVE, ProductCategory.BROILER_DRESSED,
    ProductCategory.SASSO_LIVE, ProductCategory.SASSO_DRESSED -> Green
    null -> ringColors[(category.lowercase().hashCode() and Int.MAX_VALUE) % ringColors.size] // stable per name
    else -> Violet
}

/** Coil model for a stored image reference: saved files load as File, links as-is. */
private fun imageModel(ref: String): Any = when {
    ref.startsWith("content://") || ref.startsWith("http://") || ref.startsWith("https://") -> ref
    else -> File(ref.removePrefix("file://"))
}

/**
 * Round product image inside a coloured ring. Shows the photo when there is one, and otherwise (or if
 * the photo can't be loaded) the category icon.
 */
@Composable
fun ProductThumbnail(
    imageUri: String,
    category: String,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    /** Web copy of the photo (from cloud sync), used when the local file is missing. */
    fallbackUrl: String = ""
) {
    val color = categoryColor(category)
    val surface = MaterialTheme.colorScheme.surface
    val ringWidth = if (size >= 56.dp) 2.5.dp else 2.dp
    val gap = if (size >= 56.dp) 3.dp else 2.dp

    val fallback: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().background(color.copy(alpha = 0.2f).compositeOver(surface)), contentAlignment = Alignment.Center) {
            Icon(categoryIcon(category), contentDescription = name, tint = lerp(color, MaterialTheme.colorScheme.onSurface, 0.35f), modifier = Modifier.size(size * 0.4f))
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .border(ringWidth, color, CircleShape)
            .padding(ringWidth + gap)
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        // Local photo first, then the cloud copy, then the category icon. Never a blank tile.
        val remote = fallbackUrl.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        val remoteOrIcon: @Composable () -> Unit = {
            if (remote == null) fallback() else SubcomposeAsyncImage(
                model = remote, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                loading = { fallback() }, error = { fallback() }
            )
        }
        if (imageUri.isBlank()) {
            remoteOrIcon()
        } else {
            SubcomposeAsyncImage(
                model = imageModel(imageUri),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { fallback() },
                error = { remoteOrIcon() }
            )
        }
    }
}
