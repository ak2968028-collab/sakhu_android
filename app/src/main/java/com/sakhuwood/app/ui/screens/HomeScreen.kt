package com.sakhuwood.app.ui.screens

import androidx.compose.foundation.BorderStroke
import com.sakhuwood.app.ui.components.woodGrain
import com.sakhuwood.app.ui.components.FramePreview
import com.sakhuwood.app.pdf.ShareUtils
import com.sakhuwood.app.model.FrameTemplateType
import com.sakhuwood.app.data.CommonWoodSections
import com.sakhuwood.app.cad.calculateTimberPrice
import com.sakhuwood.app.cad.CadEngine
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.DoorFront
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.ViewQuilt
import com.sakhuwood.app.BuildConfig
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
    onOpenTemplate: (FrameTemplateType) -> Unit,
    onToast: (String) -> Unit,
    onOpenPalla: () -> Unit,
    onCheckUpdates: () -> Unit = {},
    hasUpdate: Boolean = false,
) {
    var showRateDialog by remember { mutableStateOf(false) }
    var showRateCard by remember { mutableStateOf(false) }
    val templates = remember {
        FrameTemplateType.entries
            .filter { it != FrameTemplateType.BLANK }
            .map { it to CadEngine.templateSpec(it, "home-${it.name}").bars }
    }
    val quoteCount = state.combinedItems.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Hero Rate & Full-Page CAD CTA Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .woodGrain(seed = 21)
                .border(1.dp, AppColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 22.dp),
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

        // 3. Ready frame templates
        SectionHeader(title = "Start from a frame")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            templates.forEach { (type, bars) ->
                Surface(
                    onClick = { onOpenTemplate(type) },
                    modifier = Modifier.width(104.dp).padding(bottom = 4.dp),
                    color = Color.White,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, AppColors.Border),
                    shadowElevation = 3.dp,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FramePreview(
                            bars,
                            Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .background(Brush.verticalGradient(listOf(Color.White, AppColors.Warm)))
                                .padding(8.dp),
                        )
                        Text(
                            text = type.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AppColors.Ink,
                            maxLines = 1,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                }
            }
        }

        // 4. Shop Tools Card
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        ) {
            SectionHeader(title = "Shop Tools", modifier = Modifier.padding(horizontal = 2.dp))
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                ToolTile(Icons.Outlined.Edit, "CAD Draw", AppColors.Accent, Color.White, Modifier.weight(1f), onClick = onOpenDraw)
                ToolTile(Icons.Outlined.Calculate, "Wood Calc", AppColors.Chip, AppColors.WoodDark, Modifier.weight(1f), onClick = onOpenSingleCalc)
                ToolTile(Icons.Outlined.TableChart, "Rate Card", AppColors.Chip, AppColors.WoodDark, Modifier.weight(1f)) { showRateCard = true }
                ToolTile(Icons.Outlined.CurrencyRupee, "Set Rate", AppColors.Chip, AppColors.WoodDark, Modifier.weight(1f)) { showRateDialog = true }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                ToolTile(
                    icon = Icons.Outlined.ReceiptLong,
                    label = "Quotation",
                    badge = if (quoteCount > 0) "$quoteCount" else null,
                    bg = AppColors.WoodDark,
                    tint = Color.White,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppScreen.QUOTE) },
                )
                ToolTile(Icons.Outlined.ViewQuilt, "Catalogue", AppColors.Chip, AppColors.WoodDark, Modifier.weight(1f)) {
                    onNavigate(AppScreen.CATALOGUE)
                }
                ToolTile(Icons.Outlined.LocationOn, "Shop Map", AppColors.Chip, AppColors.WoodDark, Modifier.weight(1f)) {
                    onNavigate(AppScreen.MAP)
                }
                ToolTile(Icons.Outlined.DoorFront, "Door Palla", AppColors.Accent, Color.White, Modifier.weight(1f), onClick = onOpenPalla)
            }
        }

        // 5. Compact Shop Identity Footer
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
                        text = state.settings.shopName,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppColors.WoodDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = state.settings.shopAddress,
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
                        text = "GST: ${state.settings.shopGstin.takeLast(6)}",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppColors.WoodDark,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Compact version & update check footer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
                    Text(
                        text = "Sakhu Wood v${BuildConfig.VERSION_NAME}",
                        fontSize = 11.sp,
                        color = AppColors.Muted,
                        fontWeight = FontWeight.Medium,
                    )
            Surface(
                color = if (hasUpdate) AppColors.Accent else AppColors.Warm,
                shape = RoundedCornerShape(99.dp),
                onClick = onCheckUpdates,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Outlined.SystemUpdate,
                        contentDescription = "Check for updates",
                        tint = if (hasUpdate) Color.White else AppColors.WoodDark,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = if (hasUpdate) "Update available" else "Check for updates",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (hasUpdate) Color.White else AppColors.WoodDark,
                    )
                }
            }
        }
    }

    if (showRateCard) {
        RateCardSheet(
            ratePerCft = state.ratePerCft,
            onToast = onToast,
            onDismiss = { showRateCard = false },
        )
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

/** Price of one running foot for each common section at today's rate, ready to share. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RateCardSheet(ratePerCft: Double, onToast: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val rows = CommonWoodSections.map {
        it to calculateTimberPrice(1.0, it.widthIn, it.breadthIn, ratePerCft).priceOne
    }
    val shareText = buildString {
        appendLine("*${ShopInfo.NAME}*")
        appendLine("Desi Sakhu rate: ₹${formatRate(ratePerCft)} per CFT")
        rows.forEach { (s, price) -> appendLine("${s.shortLabel}  —  ₹${formatInr(price)} per running ft") }
    }.trim()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 24.dp)) {
            Text("Rate Card", fontSize = 18.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)
            Text("At ₹${formatRate(ratePerCft)} per CFT", fontSize = 12.sp, color = AppColors.Muted)
            Spacer(Modifier.height(12.dp))
            rows.forEach { (section, price) ->
                HorizontalDivider(color = AppColors.Border)
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(section.label, fontSize = 12.5.sp, color = AppColors.Ink, modifier = Modifier.weight(1f))
                    Text("₹${formatInr(price)}/ft", fontSize = 13.sp, fontWeight = FontWeight.Black, color = AppColors.Accent)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    label = "Share on WhatsApp",
                    background = AppColors.WhatsApp,
                    height = 46.dp,
                    modifier = Modifier.weight(1.4f),
                    onClick = {
                        runCatching { ShareUtils.shareTextOnWhatsApp(context, shareText) }
                            .onFailure { onToast("No app available to open WhatsApp") }
                    },
                )
                PillButton(
                    label = "Copy",
                    background = AppColors.WoodDark,
                    height = 46.dp,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        ShareUtils.copyToClipboard(context, "Rate card", shareText)
                        onToast("Rate card copied")
                    },
                )
            }
        }
    }
}
