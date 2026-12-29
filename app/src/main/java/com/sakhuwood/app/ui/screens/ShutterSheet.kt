package com.sakhuwood.app.ui.screens

import android.graphics.RectF
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakhuwood.app.cad.findSections
import com.sakhuwood.app.cad.formatInr
import com.sakhuwood.app.cad.shutterCost
import com.sakhuwood.app.model.SectionFill
import com.sakhuwood.app.model.ShutterDesign
import com.sakhuwood.app.model.ShutterKind
import com.sakhuwood.app.model.fmtDim
import com.sakhuwood.app.model.formatFeetInches
import com.sakhuwood.app.render.Frame3DRenderer
import com.sakhuwood.app.render.ShutterPainter
import com.sakhuwood.app.state.CadWorkspaceState
import com.sakhuwood.app.ui.components.CompactNumberField
import com.sakhuwood.app.ui.components.PillButton
import com.sakhuwood.app.ui.components.SectionHeader
import com.sakhuwood.app.ui.theme.AppColors
import kotlin.math.hypot

/**
 * Fits a palla or khidki design into each opening of the current drawing.
 * Users can drag the 3D preview to inspect from any angle and tap directly on any opening badge
 * to select that exact section!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShutterSheet(
    cad: CadWorkspaceState,
    pallaRate: Double,
    khidkiRate: Double,
    initialSectionIndex: Int = 0,
    onApply: (fills: List<SectionFill>, pallaRate: Double, khidkiRate: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val sections = remember(cad.bars) { findSections(cad.bars) }
    var fills by remember { mutableStateOf(cad.fills) }
    var selected by remember(initialSectionIndex, sections.size) {
        mutableIntStateOf(initialSectionIndex.coerceIn(0, (sections.size - 1).coerceAtLeast(0)))
    }
    var yaw by remember { mutableFloatStateOf(-24f) }
    var pitch by remember { mutableFloatStateOf(14f) }
    var lastCentres by remember { mutableStateOf<Map<Int, Pair<Float, Float>>>(emptyMap()) }

    var pallaTxt by remember { mutableStateOf(if (pallaRate > 0) fmtDim(pallaRate) else "") }
    var khidkiTxt by remember { mutableStateOf(if (khidkiRate > 0) fmtDim(khidkiRate) else "") }
    fun num(s: String) = s.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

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
            Text("Palla & Khidki", fontSize = 18.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)
            if (sections.isEmpty()) {
                Text(
                    "No opening found. Draw a frame with two uprights joined by a top piece.",
                    fontSize = 13.sp,
                    color = AppColors.Muted,
                )
                return@Column
            }
            val current = sections[selected.coerceIn(0, sections.lastIndex)]
            val fill = fills.lastOrNull { current.contains(it.x, it.y) }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.CadBg)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, _, _ ->
                            yaw += pan.x * 0.45f
                            pitch = (pitch + pan.y * 0.35f).coerceIn(-85f, 85f)
                        }
                    }
                    .pointerInput(sections.size) {
                        detectTapGestures { offset ->
                            val hit = lastCentres.entries.minByOrNull { (_, pt) ->
                                hypot(offset.x - pt.first, offset.y - pt.second)
                            }
                            if (hit != null && hypot(offset.x - hit.value.first, offset.y - hit.value.second) <= 72f) {
                                selected = (hit.key - 1).coerceIn(0, sections.lastIndex)
                            }
                        }
                    },
            ) {
                Canvas(Modifier.fillMaxWidth().height(230.dp)) {
                    drawIntoCanvas { canvas ->
                        lastCentres = Frame3DRenderer.render(
                            c = canvas.nativeCanvas,
                            area = RectF(0f, 0f, size.width, size.height),
                            bars = cad.bars,
                            fills = fills,
                            face = cad.breadthIn,
                            depth = cad.widthIn,
                            yawDeg = yaw,
                            pitchDeg = pitch,
                            swingDeg = 32f,
                            zoom = 1.05f,
                            showDimensions = false,
                            showOpeningBadges = true,
                            highlightOpening = selected + 1,
                        )
                    }
                }
                Text(
                    text = "Tap opening number • Drag to rotate 3D",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.WoodDark.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp),
                )
            }

            SectionHeader("Selected Opening")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                sections.forEachIndexed { i, s ->
                    FilterChip(
                        selected = i == selected,
                        onClick = { selected = i },
                        label = { Text("${i + 1}:  ${formatFeetInches(s.width)} × ${formatFeetInches(s.height)}", fontSize = 11.5.sp) },
                    )
                }
            }

            // Replaces whatever the selected opening holds; null leaves it empty.
            fun set(design: ShutterDesign?, leaves: Int) {
                val others = fills.filterNot { current.contains(it.x, it.y) }
                fills = if (design == null) others else others + SectionFill(current.centreX, current.centreY, design, leaves)
            }
            val leaves = fill?.leaves ?: if (current.width > 42) 2 else 1

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(fill == null, { set(null, leaves) }, { Text("Open") })
                ShutterKind.entries.forEach { kind ->
                    FilterChip(
                        selected = fill?.design?.kind == kind,
                        onClick = { set(ShutterDesign.entries.first { it.kind == kind }, leaves) },
                        label = { Text(kind.label) },
                    )
                }
            }

            if (fill != null) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShutterDesign.entries.filter { it.kind == fill.design.kind }.forEach { design ->
                        Surface(
                            onClick = { set(design, leaves) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (design == fill.design) AppColors.Warm else Color.White,
                            border = BorderStroke(
                                if (design == fill.design) 2.dp else 1.dp,
                                if (design == fill.design) AppColors.Accent else AppColors.Border,
                            ),
                        ) {
                            Column(Modifier.padding(6.dp).width(70.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Canvas(Modifier.size(width = 48.dp, height = 74.dp)) {
                                    drawIntoCanvas {
                                        ShutterPainter.leaf(it.nativeCanvas, RectF(0f, 0f, size.width, size.height), design, size.width / 24f)
                                    }
                                }
                                Text(design.label, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = AppColors.Ink, maxLines = 1)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(leaves == 1, { set(fill.design, 1) }, { Text("Single leaf") })
                    FilterChip(leaves == 2, { set(fill.design, 2) }, { Text("Double leaf") })
                }
                PillButton(
                    label = "Use this in all openings",
                    background = AppColors.Warm,
                    foreground = AppColors.WoodDark,
                    borderColor = AppColors.Border,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { fills = sections.map { SectionFill(it.centreX, it.centreY, fill.design, fill.leaves) } },
                )
            }

            SectionHeader("Rate per sq ft (₹)")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactNumberField(pallaTxt, { pallaTxt = it }, "Palla rate", Modifier.weight(1f))
                CompactNumberField(khidkiTxt, { khidkiTxt = it }, "Khidki rate", Modifier.weight(1f))
            }
            val cost = shutterCost(cad.bars, fills, cad.breadthIn, num(pallaTxt), num(khidkiTxt))
            Text(
                "Shutters add ₹${formatInr(cost)} per frame" + if (cost == 0.0 && fills.isNotEmpty()) " — enter a rate" else "",
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                color = AppColors.Accent,
            )
            PillButton(
                label = "Apply to Drawing",
                height = 48.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onApply(fills, num(pallaTxt), num(khidkiTxt)) },
            )
        }
    }
}
