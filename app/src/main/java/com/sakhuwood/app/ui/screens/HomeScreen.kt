package com.sakhuwood.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ViewQuilt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakhuwood.app.cad.CadMath
import com.sakhuwood.app.cad.formatInr
import com.sakhuwood.app.cad.formatRate
import com.sakhuwood.app.data.ShopInfo
import com.sakhuwood.app.model.AppScreen
import com.sakhuwood.app.model.WoodProduct
import com.sakhuwood.app.model.fmtDim
import com.sakhuwood.app.state.AppUiState
import com.sakhuwood.app.ui.components.AppCard
import com.sakhuwood.app.ui.components.CompactNumberField
import com.sakhuwood.app.ui.components.PillButton
import com.sakhuwood.app.ui.components.SectionHeader
import com.sakhuwood.app.ui.theme.AppColors

@Composable
fun HomeScreen(
    state: AppUiState,
    onOpenDraw: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onSelectProduct: (WoodProduct) -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onOpenSingleCalc: () -> Unit,
    onChangeRate: (Double) -> Unit,
) {
    var showRateDialog by remember { mutableStateOf(false) }
    val quoteCount = state.combinedItems.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Hero Rate & Full-Page CAD CTA Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(listOf(AppColors.WoodDark, AppColors.WoodMid))
                )
                .padding(horizontal = 16.dp, vertical = 18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DESI SAKHU (SAL) RATE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = AppColors.Gold,
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.clickable { showRateDialog = true },
                    ) {
                        Text(
                            text = "₹${formatRate(state.ratePerCft)}",
                            fontSize = 29.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "/ CFT  ✎",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.Gold,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Real-Scale AutoCAD Frame Planner",
                        fontSize = 11.5.sp,
                        color = Color.White.copy(alpha = 0.85f),
                        fontWeight = FontWeight.Medium,
                    )
                }
                PillButton(
                    label = "CAD Draw",
                    icon = Icons.Outlined.Architecture,
                    background = AppColors.Accent,
                    height = 46.dp,
                    onClick = onOpenDraw,
                )
            }
        }

        // 2. Quick Summary Cards (Design Catalogue + Current Quotation)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickStatCard(
                icon = Icons.Outlined.ViewQuilt,
                iconBg = Color(0xFFE0F2FE),
                iconTint = Color(0xFF0284C7),
                label = "Design Catalogue",
                value = "${state.allCatalogDesigns.size} Designs",
                sub = "${state.customDesigns.size} custom • Import / Export",
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(AppScreen.CATALOGUE) },
            )
            QuickStatCard(
                icon = Icons.Outlined.ReceiptLong,
                iconBg = Color(0xFFFFEDD5),
                iconTint = AppColors.Accent,
                label = "Quotation",
                value = if (quoteCount > 0) "₹${formatInr(state.grandTotal, false)}" else "Empty",
                sub = if (quoteCount > 0) "$quoteCount ${if (quoteCount == 1) "item" else "items"} ready for PDF" else "Tap to add or view",
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(AppScreen.QUOTE) },
            )
        }

        // 3. Shop Tools Card
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        ) {
            SectionHeader(title = "Shop Tools", modifier = Modifier.padding(horizontal = 2.dp))
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ToolTile(
                    icon = Icons.Outlined.Edit,
                    label = "Draw",
                    bg = AppColors.Accent,
                    tint = Color.White,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDraw,
                )
                ToolTile(
                    icon = Icons.Outlined.Calculate,
                    label = "Single Calc",
                    bg = AppColors.Chip,
                    tint = AppColors.WoodDark,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenSingleCalc,
                )
                ToolTile(
                    icon = Icons.Outlined.ReceiptLong,
                    label = "Quote",
                    badge = if (quoteCount > 0) "$quoteCount" else null,
                    bg = AppColors.WoodDark,
                    tint = Color.White,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppScreen.QUOTE) },
                )
                ToolTile(
                    icon = Icons.Outlined.ViewQuilt,
                    label = "Catalogue",
                    sub = "${state.allCatalogDesigns.size}",
                    bg = AppColors.Chip,
                    tint = AppColors.WoodDark,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppScreen.CATALOGUE) },
                )
                ToolTile(
                    icon = Icons.Outlined.LocationOn,
                    label = "Map",
                    bg = AppColors.Chip,
                    tint = AppColors.WoodDark,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppScreen.MAP) },
                )
            }
        }

        Spacer(Modifier.weight(1f))

        // 4. Compact Shop Identity Footer
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            color = AppColors.WarmCard,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            elevation = 0.dp,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ShopInfo.NAME,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppColors.WoodDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = ShopInfo.ADDRESS,
                        fontSize = 10.2.sp,
                        color = AppColors.Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = AppColors.Warm,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = "GST: ${ShopInfo.GSTIN.takeLast(6)}",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppColors.WoodDark,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }

    if (showRateDialog) {
        var text by remember { mutableStateOf(fmtDim(state.ratePerCft)) }
        AlertDialog(
            onDismissRequest = { showRateDialog = false },
            containerColor = Color.White,
            title = { Text("Update Desi Sakhu Rate", fontWeight = FontWeight.Black, color = AppColors.WoodDark) },
            text = {
                CompactNumberField(
                    value = text,
                    onValueChange = { text = it },
                    label = "Rate per CFT (₹)",
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                PillButton(
                    label = "Save Rate",
                    onClick = {
                        onChangeRate(CadMath.parseDoubleOr(text, ShopInfo.DEFAULT_RATE))
                        showRateDialog = false
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { showRateDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun QuickStatCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier,
        color = Color.White,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, AppColors.Border),
        shadowElevation = 1.dp,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(21.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label.uppercase(),
                    fontSize = 9.8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    color = AppColors.Muted,
                    maxLines = 1,
                )
                Text(
                    text = value,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    color = AppColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = sub,
                    fontSize = 10.sp,
                    color = AppColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ToolTile(
    icon: ImageVector,
    label: String,
    bg: Color,
    tint: Color,
    modifier: Modifier = Modifier,
    sub: String? = null,
    badge: String? = null,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        Box {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            }
            if (badge != null) {
                Surface(
                    color = AppColors.Accent,
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Text(
                        text = badge,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = AppColors.Ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (sub != null) {
            Text(
                text = sub,
                fontSize = 9.sp,
                color = AppColors.Muted,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
