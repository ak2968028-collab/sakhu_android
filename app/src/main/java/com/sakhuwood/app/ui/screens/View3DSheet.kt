package com.sakhuwood.app.ui.screens

import android.graphics.RectF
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.sakhuwood.app.render.Frame3DRenderer
import com.sakhuwood.app.state.CadWorkspaceState
import com.sakhuwood.app.ui.theme.AppColors
import kotlin.math.hypot

/**
 * Interactive all-axis 3D orbit viewer for the current CAD drawing & its fitted palla/khidki.
 * Drag to rotate on yaw/pitch (Front, Back, Left, Right, Top, Bottom), pinch to zoom,
 * swing shutters open/closed, and tap an opening badge to edit that opening's shutter!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun View3DSheet(
    cad: CadWorkspaceState,
    onSelectSection: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var yaw by remember { mutableFloatStateOf(-28f) }
    var pitch by remember { mutableFloatStateOf(16f) }
    var zoom by remember { mutableFloatStateOf(1.05f) }
    var swing by remember { mutableFloatStateOf(32f) }
    var showDims by remember { mutableStateOf(true) }
    var lastCentres by remember { mutableStateOf<Map<Int, Pair<Float, Float>>>(emptyMap()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("3D Orbit View", fontSize = 18.sp, fontWeight = FontWeight.Black, color = AppColors.WoodDark)
                    Text("Drag to rotate all axes • Pinch to zoom • Tap badge to fit shutter", fontSize = 10.5.sp, color = AppColors.Muted)
                }
            }

            // Interactive 3D canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(330.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(AppColors.CadBg)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoomChange, _ ->
                            yaw += pan.x * 0.45f
                            pitch = (pitch + pan.y * 0.40f).coerceIn(-89f, 89f)
                            zoom = (zoom * zoomChange).coerceIn(0.55f, 2.8f)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val hit = lastCentres.entries.minByOrNull { (_, pt) ->
                                hypot(offset.x - pt.first, offset.y - pt.second)
                            }
                            if (hit != null && hypot(offset.x - hit.value.first, offset.y - hit.value.second) <= 64f) {
                                onSelectSection(hit.key - 1)
                            }
                        }
                    },
            ) {
                Canvas(Modifier.fillMaxWidth().height(330.dp)) {
                    drawIntoCanvas { canvas ->
                        lastCentres = Frame3DRenderer.render(
                            c = canvas.nativeCanvas,
                            area = RectF(0f, 0f, size.width, size.height),
                            bars = cad.bars,
                            fills = cad.fills,
                            face = cad.breadthIn,
                            depth = cad.widthIn,
                            yawDeg = yaw,
                            pitchDeg = pitch,
                            swingDeg = swing,
                            zoom = zoom,
                            showDimensions = showDims,
                            showOpeningBadges = true,
                        )
                    }
                }
                Surface(
                    color = AppColors.WoodDark.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                ) {
                    Text(
                        text = "Yaw ${yaw.toInt() % 360}°  •  Pitch ${pitch.toInt()}°",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }

            // Quick Axis Presets
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    "Iso" to (-28f to 16f),
                    "Front" to (0f to 0f),
                    "Back" to (180f to 0f),
                    "Left" to (90f to 0f),
                    "Right" to (-90f to 0f),
                    "Top" to (0f to 85f),
                    "Bottom" to (0f to -85f),
                ).forEach { (label, angles) ->
                    val active = kotlin.math.abs(yaw - angles.first) < 4f && kotlin.math.abs(pitch - angles.second) < 4f
                    FilterChip(
                        selected = active,
                        onClick = {
                            yaw = angles.first
                            pitch = angles.second
                            zoom = 1.05f
                        },
                        label = { Text(label, fontSize = 11.5.sp) },
                    )
                }
            }

            // Shutter swing angle + Sizes toggle
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Open ${swing.toInt()}°", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = AppColors.WoodDark)
                Slider(
                    value = swing,
                    onValueChange = { swing = it },
                    valueRange = 0f..90f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = AppColors.Accent, activeTrackColor = AppColors.Accent),
                )
                Text("Sizes", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AppColors.WoodDark)
                Switch(
                    checked = showDims,
                    onCheckedChange = { showDims = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = AppColors.Accent),
                )
            }
        }
    }
}
