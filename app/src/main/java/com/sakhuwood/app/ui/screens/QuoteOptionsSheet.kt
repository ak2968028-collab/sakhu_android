package com.sakhuwood.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakhuwood.app.model.QuotationMeta
import com.sakhuwood.app.model.fmtDim
import com.sakhuwood.app.ui.components.CompactNumberField
import com.sakhuwood.app.ui.components.PillButton
import com.sakhuwood.app.ui.components.SectionHeader
import com.sakhuwood.app.ui.theme.AppColors

/** Discount, tax, extra charges, notes and which sections the PDF should contain. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuoteOptionsSheet(
    meta: QuotationMeta,
    onSave: (QuotationMeta) -> Unit,
    onDismiss: () -> Unit,
) {
    fun show(v: Double) = if (v > 0) fmtDim(v) else ""
    var discount by remember { mutableStateOf(show(meta.discountPct)) }
    var gst by remember { mutableStateOf(show(meta.gstPct)) }
    var labour by remember { mutableStateOf(show(meta.labourCharge)) }
    var transport by remember { mutableStateOf(show(meta.transportCharge)) }
    var advance by remember { mutableStateOf(show(meta.advancePaid)) }
    var notes by remember { mutableStateOf(meta.notes) }
    var drawings by remember { mutableStateOf(meta.includeDrawings) }
    var cutting by remember { mutableStateOf(meta.includeCuttingList) }
    var bank by remember { mutableStateOf(meta.includeBankDetails) }

    fun amount(s: String) = s.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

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
            Text("Quotation Options", fontSize = 18.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)

            SectionHeader("Discount & tax")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactNumberField(discount, { discount = it }, "Discount %", Modifier.weight(1f))
                CompactNumberField(gst, { gst = it }, "GST %", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("0", "5", "12", "18").forEach { rate ->
                    FilterChip(
                        selected = amount(gst) == amount(rate),
                        onClick = { gst = if (rate == "0") "" else rate },
                        label = { Text("GST $rate%", fontSize = 11.sp) },
                    )
                }
            }

            SectionHeader("Charges & payment (₹)")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactNumberField(labour, { labour = it }, "Labour", Modifier.weight(1f))
                CompactNumberField(transport, { transport = it }, "Transport", Modifier.weight(1f))
                CompactNumberField(advance, { advance = it }, "Advance", Modifier.weight(1f))
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes & terms (printed on PDF)") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            SectionHeader("Include in PDF")
            OptionSwitch("Frame elevation drawings", drawings) { drawings = it }
            OptionSwitch("Cutting list", cutting) { cutting = it }
            OptionSwitch("Bank details", bank) { bank = it }

            PillButton(
                label = "Apply",
                height = 48.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onSave(
                        meta.copy(
                            discountPct = amount(discount).coerceAtMost(100.0),
                            gstPct = amount(gst).coerceAtMost(100.0),
                            labourCharge = amount(labour),
                            transportCharge = amount(transport),
                            advancePaid = amount(advance),
                            notes = notes.trim(),
                            includeDrawings = drawings,
                            includeCuttingList = cutting,
                            includeBankDetails = bank,
                        )
                    )
                },
            )
        }
    }
}

@Composable
private fun OptionSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, fontSize = 13.sp, color = AppColors.Ink, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
