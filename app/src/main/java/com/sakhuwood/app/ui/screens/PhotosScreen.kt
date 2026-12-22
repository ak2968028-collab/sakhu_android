package com.sakhuwood.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sakhuwood.app.model.ShopPhoto
import com.sakhuwood.app.ui.theme.AppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.max

private const val PHOTOS_PER_PAGE = 6 // 2 columns × 3 rows — fills one screen with ZERO scroll!

/**
 * Single-screen non-scrollable paged wood catalogue (2 × 3 grid per page).
 * Tapping any photo opens a full-screen pinch-zoom swipe viewer.
 */
@Composable
fun PhotosScreen(photos: List<ShopPhoto>) {
    var pageIndex by remember { mutableIntStateOf(0) }
    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }

    val pageCount = max(1, ceil(photos.size.toDouble() / PHOTOS_PER_PAGE).toInt())
    val safePage = pageIndex.coerceIn(0, pageCount - 1)
    val visible = photos.drop(safePage * PHOTOS_PER_PAGE).take(PHOTOS_PER_PAGE)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Wood Catalogue (${photos.size})",
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                color = AppColors.WoodDark,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Tap to zoom",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = AppColors.Muted,
            )
        }

        if (photos.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.PhotoLibrary, null, tint = AppColors.WoodLight, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("No catalogue photos yet", fontWeight = FontWeight.Bold, color = AppColors.WoodDark)
                }
            }
        } else {
            // 3 equal-weight rows × 2 equal-weight columns
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (rowIdx in 0 until 3) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (colIdx in 0 until 2) {
                            val localIdx = rowIdx * 2 + colIdx
                            if (localIdx < visible.size) {
                                val photo = visible[localIdx]
                                val globalIdx = safePage * PHOTOS_PER_PAGE + localIdx
                                PhotoCard(
                                    photo = photo,
                                    modifier = Modifier.weight(1f),
                                    onClick = { viewerStartIndex = globalIdx },
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Bottom Pager Bar
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AppColors.Border),
                modifier = Modifier.fillMaxWidth().height(44.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        color = if (safePage > 0) AppColors.Warm else AppColors.Bg,
                        shape = RoundedCornerShape(8.dp),
                        onClick = { if (safePage > 0) pageIndex = safePage - 1 },
                        enabled = safePage > 0,
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, tint = AppColors.WoodDark, modifier = Modifier.size(18.dp))
                            Text("Prev", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.WoodDark)
                        }
                    }
                    Text(
                        text = "Page ${safePage + 1} of $pageCount",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = AppColors.WoodDark,
                    )
                    Surface(
                        color = if (safePage < pageCount - 1) AppColors.Warm else AppColors.Bg,
                        shape = RoundedCornerShape(8.dp),
                        onClick = { if (safePage < pageCount - 1) pageIndex = safePage + 1 },
                        enabled = safePage < pageCount - 1,
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Next", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.WoodDark)
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = AppColors.WoodDark, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    val startIdx = viewerStartIndex
    if (startIdx != null) {
        PhotoViewerDialog(
            photos = photos,
            initialIndex = startIdx,
            onDismiss = { viewerStartIndex = null },
        )
    }
}

@Composable
private fun PhotoCard(
    photo: ShopPhoto,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bmp by rememberAssetBitmap(photo.assetPath, maxDim = 480)
    Surface(
        modifier = modifier.fillMaxSize().clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AppColors.Border),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(AppColors.Warm),
                contentAlignment = Alignment.Center,
            ) {
                val image = bmp
                if (image != null) {
                    Image(
                        bitmap = image.asImageBitmap(),
                        contentDescription = photo.caption,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Text(
                text = photo.caption,
                fontSize = 10.2.sp,
                fontWeight = FontWeight.SemiBold,
                color = AppColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun PhotoViewerDialog(
    photos: List<ShopPhoto>,
    initialIndex: Int,
    onDismiss: () -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { photos.size })

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, "Close", tint = Color.White)
                }
                Text(
                    text = "${pagerState.currentPage + 1} / ${photos.size}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f),
                )
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { page ->
                var scale by remember { mutableFloatStateOf(1f) }
                var tx by remember { mutableFloatStateOf(0f) }
                var ty by remember { mutableFloatStateOf(0f) }
                val bmp by rememberAssetBitmap(photos[page].assetPath, maxDim = 1280)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(page) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val next = (scale * zoom).coerceIn(1f, 5f)
                                scale = next
                                if (next > 1f) {
                                    tx += pan.x
                                    ty += pan.y
                                } else {
                                    tx = 0f
                                    ty = 0f
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    bmp?.let {
                        Image(
                            bitmap = it.asImageBitmap(),
                            contentDescription = photos[page].caption,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(scaleX = scale, scaleY = scale, translationX = tx, translationY = ty),
                        )
                    }
                }
            }

            Text(
                text = photos[pagerState.currentPage].caption,
                color = AppColors.Gold,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }
    }
}

@Composable
private fun rememberAssetBitmap(assetPath: String, maxDim: Int): androidx.compose.runtime.State<Bitmap?> {
    val context = LocalContext.current.applicationContext
    return produceState<Bitmap?>(initialValue = null, key1 = assetPath, key2 = maxDim) {
        value = withContext(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }
            } catch (_: Exception) {
                null
            }
        }
    }
}
