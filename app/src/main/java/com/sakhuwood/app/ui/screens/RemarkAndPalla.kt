package com.sakhuwood.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakhuwood.app.cad.formatInr
import com.sakhuwood.app.model.PallaSpec
import com.sakhuwood.app.model.fmtDim
import com.sakhuwood.app.ui.components.CompactNumberField
import com.sakhuwood.app.ui.components.PillButton
import com.sakhuwood.app.ui.components.SectionHeader
import com.sakhuwood.app.ui.theme.AppColors

private val ROOMS = listOf(
    "Kitchen", "Bedroom", "Main Door", "Hall", "Bathroom", "Pooja Room", "Store Room", "Balcony", "Shop",
)

/** Where a frame or palla goes: tap a room or type your own words. */
@Composable
fun RemarkPicker(remark: String, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = remark,
            onValueChange = onChange,
            label = { Text("Remark (room / location)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ROOMS.forEach { room ->
                FilterChip(
                    selected = remark == room,
                    onClick = { onChange(if (remark == room) "" else room) },
                    label = { Text(room, fontSize = 11.5.sp) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormSheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)
            content()
        }
    }
}

/** Asked every time a drawing is saved, so each one carries its room. */
@Composable
fun SaveFrameSheet(
    title: String,
    initialRemark: String,
    onSave: (remark: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var remark by remember { mutableStateOf(initialRemark) }
    FormSheet("Save $title", onDismiss) {
        RemarkPicker(remark) { remark = it }
        PillButton(label = "Save to Quotation", height = 48.dp, modifier = Modifier.fillMaxWidth(), onClick = { onSave(remark) })
    }
}

/** Door shutter builder. Price = width × height in sq ft × the rate typed here. */
@Composable
fun PallaSheet(
    onAdd: (PallaSpec, qty: Int, remark: String) -> Unit,
    onDismiss: () -> Unit,
    initialWidthIn: Double = 36.0,
    initialHeightIn: Double = 84.0,
    initialRemark: String = "",
    initialRate: Double = 0.0,
) {
    var widthFt by remember { mutableStateOf((initialWidthIn.toInt() / 12).toString()) }
    var widthIn by remember { mutableStateOf(fmtDim(initialWidthIn % 12)) }
    var heightFt by remember { mutableStateOf((initialHeightIn.toInt() / 12).toString()) }
    var heightIn by remember { mutableStateOf(fmtDim(initialHeightIn % 12)) }
    var leaves by remember { mutableIntStateOf(if (initialWidthIn > 42) 2 else 1) }
    var panels by remember { mutableIntStateOf(3) }
    var qty by remember { mutableStateOf("1") }
    var rate by remember { mutableStateOf(if (initialRate > 0) fmtDim(initialRate) else "") }
    var remark by remember { mutableStateOf(initialRemark) }

    fun num(s: String) = s.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val spec = PallaSpec(
        widthIn = num(widthFt) * 12 + num(widthIn),
        heightIn = num(heightFt) * 12 + num(heightIn),
        leaves = leaves,
        panels = panels,
        ratePerSqFt = num(rate),
    )
    val count = qty.toIntOrNull()?.coerceAtLeast(1) ?: 1
    val ready = spec.areaSqFt > 0 && spec.ratePerSqFt > 0

    FormSheet("Door Palla", onDismiss) {
        SectionHeader("Opening size")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactNumberField(widthFt, { widthFt = it }, "Width ft", Modifier.weight(1f), integer = true)
            CompactNumberField(widthIn, { widthIn = it }, "inch", Modifier.weight(1f))
            CompactNumberField(heightFt, { heightFt = it }, "Height ft", Modifier.weight(1f), integer = true)
            CompactNumberField(heightIn, { heightIn = it }, "inch", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(leaves == 1, { leaves = 1 }, { Text("Single leaf") })
            FilterChip(leaves == 2, { leaves = 2 }, { Text("Double leaf") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..4).forEach { n ->
                FilterChip(panels == n, { panels = n }, { Text("$n panel", fontSize = 11.5.sp) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactNumberField(rate, { rate = it }, "Rate ₹ per sq ft", Modifier.weight(1.4f))
            CompactNumberField(qty, { qty = it }, "Qty", Modifier.weight(0.8f), integer = true)
        }
        RemarkPicker(remark) { remark = it }
        Text(
            text = if (ready) {
                "${fmtDim(spec.areaSqFt)} sq ft × $count  =  ₹${formatInr(spec.areaSqFt * spec.ratePerSqFt * count)}"
            } else {
                "Enter size and rate to see the price"
            },
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            color = AppColors.Accent,
        )
        PillButton(
            label = "Add Palla to Quotation",
            enabled = ready,
            height = 48.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onAdd(spec, count, remark) },
        )
    }
}
