package com.sakhuwood.app.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoorFront
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewQuilt
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sakhuwood.app.cad.CadMath
import com.sakhuwood.app.cad.formatCft
import com.sakhuwood.app.cad.formatInr
import com.sakhuwood.app.model.QuotationItem
import com.sakhuwood.app.model.QuotationMeta
import com.sakhuwood.app.pdf.QuotationPdfGenerator
import com.sakhuwood.app.pdf.ShareUtils
import com.sakhuwood.app.state.AppUiState
import com.sakhuwood.app.state.AppViewModel
import com.sakhuwood.app.ui.components.AppCard
import com.sakhuwood.app.ui.components.CompactNumberField
import com.sakhuwood.app.ui.components.PillButton
import com.sakhuwood.app.ui.components.StatusChip
import com.sakhuwood.app.ui.theme.AppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.ceil
import kotlin.math.max

private const val ITEMS_PER_PAGE = 4

/**
 * Single-screen, non-scrollable Quotation Dashboard with direct WhatsApp PDF sharing
 * and built-in native A4 PdfRenderer preview.
 */
@Composable
fun QuotationScreen(
    state: AppUiState,
    vm: AppViewModel,
    onOpenDraw: () -> Unit,
    onOpenPalla: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items = state.combinedItems
    val isEmpty = items.isEmpty()

    var showCustomerSheet by remember { mutableStateOf(false) }
    var showAddRowSheet by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<QuotationItem?>(null) }
    var catalogSaveItem by remember { mutableStateOf<QuotationItem?>(null) }
    var previewPdfFile by remember { mutableStateOf<File?>(null) }
    var pageIndex by remember { mutableIntStateOf(0) }

    val pageCount = max(1, ceil(items.size.toDouble() / ITEMS_PER_PAGE).toInt())
    val safePage = pageIndex.coerceIn(0, pageCount - 1)
    val pageItems = items.drop(safePage * ITEMS_PER_PAGE).take(ITEMS_PER_PAGE)

    fun generateAndDo(action: (File, String) -> Unit) {
        if (isEmpty) {
            vm.showToast("Add or draw an item first")
            return
        }
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                QuotationPdfGenerator.generatePdfFile(context, items, state.meta, state.settings)
            }
            val caption = QuotationPdfGenerator.buildPlainTextSummary(items, state.meta, state.settings)
            action(file, caption)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        // 1. Summary & Direct WhatsApp PDF Action Card
        AppCard(contentPadding = PaddingValues(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Quotation (${items.size} ${if (items.size == 1) "item" else "items"})",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        color = AppColors.WoodDark,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "₹${formatInr(state.grandTotal)}",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            color = AppColors.Accent,
                        )
                        if (state.totalCft > 0.001) {
                            Spacer(Modifier.width(8.dp))
                            StatusChip(
                                label = "${formatCft(state.totalCft)} CFT",
                                background = AppColors.Warm,
                                foreground = AppColors.WoodDark,
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AppColors.Bg,
                    border = BorderStroke(1.dp, AppColors.Border),
                    onClick = { showCustomerSheet = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.PersonOutline, null, tint = AppColors.WoodDark, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = state.meta.customerName.ifBlank { "Customer" }.take(10),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AppColors.WoodDark,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Charges & PDF options, with the current breakdown at a glance
            val totals = state.totals
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = AppColors.Bg,
                border = BorderStroke(1.dp, AppColors.Border),
                onClick = { showOptionsSheet = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Tune, null, tint = AppColors.WoodDark, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = when {
                            totals.advance > 0 -> "Balance due ₹${formatInr(totals.balance)}"
                            totals.hasAdjustments -> "Incl. charges on ₹${formatInr(totals.subtotal)}"
                            else -> "Discount, GST, charges & PDF options"
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppColors.WoodDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text("Edit", fontSize = 11.sp, fontWeight = FontWeight.Black, color = AppColors.Accent)
                }
            }

            Spacer(Modifier.height(8.dp))

            // Primary Highlight Action: Share PDF on WhatsApp!
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                PillButton(
                    label = "WhatsApp PDF",
                    icon = Icons.Outlined.PictureAsPdf,
                    background = AppColors.WhatsApp,
                    enabled = !isEmpty,
                    height = 44.dp,
                    modifier = Modifier.weight(1.45f),
                    onClick = {
                        generateAndDo { file, caption ->
                            val msg = ShareUtils.sharePdfOnWhatsApp(context, file, caption, state.meta.customerPhone)
                            vm.showToast(msg)
                        }
                    },
                )
                PillButton(
                    label = "Preview A4",
                    icon = Icons.Outlined.Visibility,
                    background = AppColors.SoftOrange,
                    foreground = AppColors.Accent,
                    borderColor = AppColors.Accent.copy(alpha = 0.45f),
                    enabled = !isEmpty,
                    height = 44.dp,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        generateAndDo { file, _ -> previewPdfFile = file }
                    },
                )
            }

            Spacer(Modifier.height(7.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                PillButton(
                    label = "Share",
                    icon = Icons.Outlined.Share,
                    background = AppColors.WoodDark,
                    enabled = !isEmpty,
                    height = 38.dp,
                    fontSize = 11.5f,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        generateAndDo { file, caption -> ShareUtils.sharePdfGeneric(context, file, caption) }
                    },
                )
                PillButton(
                    label = "Print",
                    icon = Icons.Outlined.Print,
                    background = Color(0xFF1F2937),
                    enabled = !isEmpty,
                    height = 38.dp,
                    fontSize = 11.5f,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        generateAndDo { file, _ -> ShareUtils.printPdf(context, file) }
                    },
                )
                PillButton(
                    label = "WA Text",
                    icon = Icons.Outlined.Chat,
                    background = Color.White,
                    foreground = AppColors.WhatsApp,
                    borderColor = AppColors.WhatsApp.copy(alpha = 0.45f),
                    enabled = !isEmpty,
                    height = 38.dp,
                    fontSize = 11.5f,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val txt = QuotationPdfGenerator.buildPlainTextSummary(items, state.meta, state.settings)
                        ShareUtils.shareTextOnWhatsApp(context, txt, state.meta.customerPhone)
                    },
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, AppColors.Border),
                    onClick = {
                        if (!isEmpty) {
                            ShareUtils.copyToClipboard(
                                context,
                                "Quotation",
                                QuotationPdfGenerator.buildPlainTextSummary(items, state.meta, state.settings),
                            )
                            vm.showToast("Quotation text copied")
                        }
                    },
                    modifier = Modifier.size(width = 42.dp, height = 38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.ContentCopy,
                            contentDescription = "Copy",
                            tint = if (isEmpty) AppColors.Muted.copy(alpha = 0.4f) else AppColors.WoodDark,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // 2. Paginated Non-Scrollable Items Card (fills remaining screen!)
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "QUOTATION ITEMS",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.7.sp,
                    color = AppColors.Muted,
                    modifier = Modifier.weight(1f),
                )
                if (!isEmpty) {
                    Text(
                        text = "Clear",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppColors.Danger,
                        modifier = Modifier
                            .clickable { showClearDialog = true }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Spacer(Modifier.width(4.dp))
                Surface(
                    color = AppColors.Warm,
                    shape = RoundedCornerShape(8.dp),
                    onClick = { showAddRowSheet = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Add, null, tint = AppColors.WoodDark, modifier = Modifier.size(14.dp))
                        Text("Row", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.WoodDark)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            if (isEmpty) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.PictureAsPdf, null, tint = AppColors.WoodLight, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("No items in quotation yet", fontWeight = FontWeight.ExtraBold, color = AppColors.WoodDark, fontSize = 14.sp)
                        Text("Draw a real-scale frame or add a custom row.", color = AppColors.Muted, fontSize = 11.5.sp)
                        Spacer(Modifier.height(12.dp))
                        PillButton(label = "Open CAD Draw", icon = Icons.Outlined.Edit, onClick = onOpenDraw)
                    }
                }
            } else {
                Column(modifier = Modifier.weight(1f)) {
                    pageItems.forEachIndexed { localIdx, item ->
                        val globalIdx = safePage * ITEMS_PER_PAGE + localIdx + 1
                        QuotationItemRow(
                            number = globalIdx,
                            item = item,
                            onEdit = { editingItem = item },
                            onSaveToCatalog = { catalogSaveItem = item },
                            onDelete = { vm.removeItem(item.id) },
                            modifier = Modifier.weight(1f),
                        )
                        if (localIdx < pageItems.lastIndex) {
                            HorizontalDivider(color = AppColors.Warm, thickness = 1.dp)
                        }
                    }
                    repeat(ITEMS_PER_PAGE - pageItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }

                // Bottom pagination bar inside card (only when needed or compact info)
                if (pageCount > 1) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AppColors.Bg,
                            border = BorderStroke(1.dp, AppColors.Border),
                            onClick = { if (safePage > 0) pageIndex = safePage - 1 },
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Prev", tint = AppColors.WoodDark, modifier = Modifier.padding(4.dp))
                        }
                        Text(
                            text = "Page ${safePage + 1} / $pageCount",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AppColors.WoodDark,
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AppColors.Bg,
                            border = BorderStroke(1.dp, AppColors.Border),
                            onClick = { if (safePage < pageCount - 1) pageIndex = safePage + 1 },
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next", tint = AppColors.WoodDark, modifier = Modifier.padding(4.dp))
                        }
                    }
                }
            }
        }

        // 3. Compact Bottom CTA Bar (Draw Another Frame / From Catalogue / Add Row)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            PillButton(
                label = "Draw Frame",
                icon = Icons.Outlined.Edit,
                background = AppColors.WoodDark,
                height = 44.dp,
                fontSize = 11.8f,
                modifier = Modifier.weight(1.1f),
                onClick = onOpenDraw,
            )
            PillButton(
                label = "Catalogue",
                icon = Icons.Outlined.ViewQuilt,
                background = AppColors.Warm,
                foreground = AppColors.WoodDark,
                borderColor = AppColors.Border,
                height = 44.dp,
                fontSize = 11.8f,
                modifier = Modifier.weight(1f),
                onClick = { vm.navigate(com.sakhuwood.app.model.AppScreen.CATALOGUE) },
            )
            PillButton(
                label = "Palla",
                icon = Icons.Outlined.DoorFront,
                background = AppColors.Accent,
                height = 44.dp,
                fontSize = 11.8f,
                onClick = onOpenPalla,
            )
        }
    }

    // ---- Modals & Sheets ----

    if (showCustomerSheet) {
        CustomerInfoSheet(
            meta = state.meta,
            onSave = {
                vm.updateMeta(it)
                showCustomerSheet = false
                vm.showToast("Customer details saved")
            },
            onDismiss = { showCustomerSheet = false },
        )
    }

    if (showOptionsSheet) {
        QuoteOptionsSheet(
            meta = state.meta,
            onSave = {
                vm.updateMeta(it)
                showOptionsSheet = false
                vm.showToast("Quotation options saved")
            },
            onDismiss = { showOptionsSheet = false },
        )
    }

    if (showAddRowSheet) {
        AddCustomRowSheet(
            onAdd = { desc, size, sec, qty, rate ->
                vm.addCustomRow(desc, size, sec, qty, rate)
                showAddRowSheet = false
            },
            onDismiss = { showAddRowSheet = false },
        )
    }

    val editTarget = editingItem
    if (editTarget != null) {
        EditItemDialog(
            item = editTarget,
            onSave = { q, r, remark ->
                vm.updateItemRemark(editTarget.id, remark)
                vm.updateItemQty(editTarget.id, q)
                vm.updateItemRate(editTarget.id, r)
                editingItem = null
            },
            onSaveToCatalog = if (editTarget.bars.isNotEmpty()) {
                {
                    editingItem = null
                    catalogSaveItem = editTarget
                }
            } else null,
            onDismiss = { editingItem = null },
        )
    }

    val catItem = catalogSaveItem
    if (catItem != null) {
        SaveToCatalogDialog(
            defaultName = catItem.description,
            defaultCategory = if (catItem.bars.any { it.isCurved }) "Curves" else "Custom",
            onSave = { name, category ->
                vm.saveQuoteItemToCatalog(catItem, name, category)
                catalogSaveItem = null
            },
            onDismiss = { catalogSaveItem = null },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = Color.White,
            title = { Text("Clear all items?", fontWeight = FontWeight.Black, color = AppColors.WoodDark) },
            text = { Text("This removes all saved items from the current quotation.") },
            confirmButton = {
                PillButton(
                    label = "Clear All",
                    background = AppColors.Danger,
                    onClick = {
                        vm.clearQuotation()
                        pageIndex = 0
                        showClearDialog = false
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            },
        )
    }

    val pdfFile = previewPdfFile
    if (pdfFile != null) {
        PdfPreviewDialog(
            pdfFile = pdfFile,
            onWhatsApp = {
                val caption = QuotationPdfGenerator.buildPlainTextSummary(items, state.meta, state.settings)
                vm.showToast(ShareUtils.sharePdfOnWhatsApp(context, pdfFile, caption, state.meta.customerPhone))
            },
            onPrint = { ShareUtils.printPdf(context, pdfFile) },
            onShare = {
                val caption = QuotationPdfGenerator.buildPlainTextSummary(items, state.meta, state.settings)
                ShareUtils.sharePdfGeneric(context, pdfFile, caption)
            },
            onDismiss = { previewPdfFile = null },
        )
    }
}

@Composable
private fun QuotationItemRow(
    number: Int,
    item: QuotationItem,
    onEdit: () -> Unit,
    onSaveToCatalog: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = AppColors.Warm,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.size(28.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("$number", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.description,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AppColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.isLive) {
                    Spacer(Modifier.width(5.dp))
                    StatusChip("LIVE", Color(0xFFD1FAE5), Color(0xFF065F46))
                }
            }
            Text(
                text = listOf(item.remark, item.sizeLine, item.sectionLabel, "Qty ${item.qty}")
                    .filter { it.isNotBlank() }
                    .joinToString(" • "),
                fontSize = 10.2.sp,
                color = AppColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(6.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "₹${formatInr(item.amount, false)}",
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                color = AppColors.WoodDark,
            )
            Text(
                text = "₹${formatInr(item.unitPrice, false)}/ea",
                fontSize = 9.5.sp,
                color = AppColors.Muted,
            )
        }
        if (item.bars.isNotEmpty()) {
            IconButton(onClick = onSaveToCatalog, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Outlined.BookmarkAdd, "Save to Catalogue", tint = AppColors.WoodDark, modifier = Modifier.size(17.dp))
            }
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
            Icon(Icons.Outlined.DeleteOutline, "Delete", tint = AppColors.Danger, modifier = Modifier.size(17.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerInfoSheet(
    meta: QuotationMeta,
    onSave: (QuotationMeta) -> Unit,
    onDismiss: () -> Unit,
) {
    var qNo by remember { mutableStateOf(meta.quotationNo) }
    var date by remember { mutableStateOf(meta.date) }
    var name by remember { mutableStateOf(meta.customerName) }
    var phone by remember { mutableStateOf(meta.customerPhone) }
    var address by remember { mutableStateOf(meta.customerAddress) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Text("Customer & Quotation Info", fontSize = 17.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = qNo,
                    onValueChange = { qNo = it },
                    label = { Text("Quote No.") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Date") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    trailingIcon = {
                        Icon(Icons.Outlined.Today, null, modifier = Modifier.size(18.dp))
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Customer Name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("WhatsApp Phone No. (10 digits)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Address / Village / City") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            PillButton(
                label = "Save Details",
                height = 46.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onSave(
                        meta.copy(
                            quotationNo = qNo,
                            date = date,
                            customerName = name,
                            customerPhone = phone,
                            customerAddress = address,
                        )
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCustomRowSheet(
    onAdd: (desc: String, size: String, section: String, qty: Int, rate: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var desc by remember { mutableStateOf("Wooden Door") }
    var size by remember { mutableStateOf("7'-0\" × 3'-6\"") }
    var section by remember { mutableStateOf("5\" × 3\"") }
    var qty by remember { mutableStateOf("1") }
    var rate by remember { mutableStateOf("8200") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Text("Add Custom Item Row", fontSize = 17.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)
            OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, singleLine = true, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(size, { size = it }, label = { Text("Size") }, singleLine = true, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f))
                OutlinedTextField(section, { section = it }, label = { Text("Section") }, singleLine = true, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactNumberField(qty, { qty = it }, "Qty", Modifier.weight(0.8f), integer = true)
                CompactNumberField(rate, { rate = it }, "Rate (₹)", Modifier.weight(1.2f))
            }
            PillButton(
                label = "Add to Quotation",
                icon = Icons.Outlined.Add,
                height = 46.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onAdd(desc, size, section, max(1, qty.toIntOrNull() ?: 1), max(0.0, CadMath.parseDoubleOr(rate, 0.0)))
                },
            )
        }
    }
}

@Composable
private fun EditItemDialog(
    item: QuotationItem,
    onSave: (qty: Int, rate: Double, remark: String) -> Unit,
    onSaveToCatalog: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var qtyTxt by remember { mutableStateOf(item.qty.toString()) }
    var remark by remember { mutableStateOf(item.remark) }
    var rateTxt by remember { mutableStateOf(formatInr(item.unitPrice, false).replace(",", "")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text(item.description, fontWeight = FontWeight.Black, color = AppColors.WoodDark, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactNumberField(qtyTxt, { qtyTxt = it }, "Qty", Modifier.weight(0.8f), integer = true)
                    CompactNumberField(rateTxt, { rateTxt = it }, "Rate (₹)", Modifier.weight(1.2f))
                }
                RemarkPicker(remark) { remark = it }
                if (onSaveToCatalog != null) {
                    PillButton(
                        label = "Save to Design Catalogue",
                        icon = Icons.Outlined.BookmarkAdd,
                        background = AppColors.Warm,
                        foreground = AppColors.WoodDark,
                        borderColor = AppColors.Border,
                        height = 38.dp,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onSaveToCatalog,
                    )
                }
            }
        },
        confirmButton = {
            PillButton(
                label = "Update",
                onClick = {
                    onSave(
                        max(1, qtyTxt.toIntOrNull() ?: item.qty),
                        max(0.0, CadMath.parseDoubleOr(rateTxt, item.unitPrice)),
                        remark,
                    )
                },
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PdfPreviewDialog(
    pdfFile: File,
    onWhatsApp: () -> Unit,
    onPrint: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    var pageIdx by remember { mutableIntStateOf(0) }
    var totalPages by remember { mutableIntStateOf(1) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    val renderer = remember(pdfFile) {
        try {
            val fd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            PdfRenderer(fd)
        } catch (_: Exception) {
            null
        }
    }

    DisposableEffect(renderer) {
        onDispose {
            try { renderer?.close() } catch (_: Exception) {}
        }
    }

    LaunchedEffect(renderer, pageIdx) {
        val r = renderer ?: return@LaunchedEffect
        totalPages = r.pageCount.coerceAtLeast(1)
        val safe = pageIdx.coerceIn(0, totalPages - 1)
        val bmp = withContext(Dispatchers.IO) {
            val page = r.openPage(safe)
            val b = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
            b.eraseColor(android.graphics.Color.WHITE)
            page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            page.close()
            b
        }
        bitmap = bmp
        zoom = 1f
        panX = 0f
        panY = 0f
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF1E1915)),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppColors.WoodDark)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, "Close", tint = Color.White)
                }
                Text(
                    text = "A4 Quotation Preview (${pageIdx + 1}/$totalPages)",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onPrint) { Icon(Icons.Outlined.Print, "Print", tint = AppColors.Peach) }
                IconButton(onClick = onShare) { Icon(Icons.Outlined.Share, "Share", tint = AppColors.Peach) }
            }

            // Zoomable PDF Page
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(10.dp)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            val newZoom = (zoom * gestureZoom).coerceIn(1f, 4f)
                            zoom = newZoom
                            if (newZoom > 1f) {
                                panX += pan.x
                                panY += pan.y
                            } else {
                                panX = 0f
                                panY = 0f
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                val bmp = bitmap
                if (bmp != null) {
                    Surface(shadowElevation = 8.dp, color = Color.White) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "A4 Preview Page",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = zoom,
                                    scaleY = zoom,
                                    translationX = panX,
                                    translationY = panY,
                                ),
                        )
                    }
                } else {
                    Text("Rendering A4 PDF...", color = AppColors.Gold, fontWeight = FontWeight.Bold)
                }
            }

            // Bottom Action Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppColors.WoodDark)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (totalPages > 1) {
                    IconButton(onClick = { if (pageIdx > 0) pageIdx-- }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Prev", tint = Color.White)
                    }
                    Text("${pageIdx + 1}/$totalPages", color = AppColors.Peach, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    IconButton(onClick = { if (pageIdx < totalPages - 1) pageIdx++ }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next", tint = Color.White)
                    }
                }
                PillButton(
                    label = "Send PDF on WhatsApp",
                    icon = Icons.Outlined.PictureAsPdf,
                    background = AppColors.WhatsApp,
                    height = 44.dp,
                    modifier = Modifier.weight(1f),
                    onClick = onWhatsApp,
                )
            }
        }
    }
}
