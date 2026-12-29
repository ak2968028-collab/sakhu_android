package com.sakhuwood.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.ViewQuilt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakhuwood.app.BuildConfig
import com.sakhuwood.app.data.AppSettings
import com.sakhuwood.app.data.CommonWoodSections
import com.sakhuwood.app.model.AppScreen
import com.sakhuwood.app.model.ShutterDesign
import com.sakhuwood.app.model.fmtDim
import com.sakhuwood.app.state.AppUiState
import com.sakhuwood.app.ui.components.AppCard
import com.sakhuwood.app.ui.components.CompactNumberField
import com.sakhuwood.app.ui.components.PillButton
import com.sakhuwood.app.ui.components.SectionHeader
import com.sakhuwood.app.ui.theme.AppColors
import com.sakhuwood.app.update.AppUpdater

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: AppUiState,
    onSave: (AppSettings) -> Unit,
    onReset: () -> Unit,
    onCheckUpdates: () -> Unit,
    hasUpdate: Boolean,
    onNavigate: (AppScreen) -> Unit,
) {
    val context = LocalContext.current
    val cur = state.settings
    var rateTxt by remember(cur.ratePerCft) { mutableStateOf(fmtDim(cur.ratePerCft)) }
    var pallaTxt by remember(cur.pallaRate) { mutableStateOf(if (cur.pallaRate > 0) fmtDim(cur.pallaRate) else "") }
    var khidkiTxt by remember(cur.khidkiRate) { mutableStateOf(if (cur.khidkiRate > 0) fmtDim(cur.khidkiRate) else "") }
    var gstPct by remember(cur.defaultGstPct) { mutableStateOf(cur.defaultGstPct) }
    var widthIn by remember(cur.defaultWidthIn) { mutableStateOf(cur.defaultWidthIn) }
    var breadthIn by remember(cur.defaultBreadthIn) { mutableStateOf(cur.defaultBreadthIn) }
    var gridStepIn by remember(cur.defaultGridStepIn) { mutableStateOf(cur.defaultGridStepIn) }
    var orthoLock by remember(cur.defaultOrthoLock) { mutableStateOf(cur.defaultOrthoLock) }
    var osnapEnabled by remember(cur.defaultOsnapEnabled) { mutableStateOf(cur.defaultOsnapEnabled) }
    var realThickness by remember(cur.defaultRealThickness) { mutableStateOf(cur.defaultRealThickness) }
    var shopName by remember(cur.shopName) { mutableStateOf(cur.shopName) }
    var shopTagline by remember(cur.shopTagline) { mutableStateOf(cur.shopTagline) }
    var shopAddress by remember(cur.shopAddress) { mutableStateOf(cur.shopAddress) }
    var shopGstin by remember(cur.shopGstin) { mutableStateOf(cur.shopGstin) }
    var shopPhone by remember(cur.shopPhone) { mutableStateOf(cur.shopPhone) }
    var showResetConfirm by remember { mutableStateOf(false) }

    fun saveAll() {
        onSave(
            AppSettings(
                ratePerCft = rateTxt.toDoubleOrNull()?.coerceAtLeast(1.0) ?: cur.ratePerCft,
                pallaRate = pallaTxt.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                khidkiRate = khidkiTxt.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                defaultGstPct = gstPct,
                defaultWidthIn = widthIn,
                defaultBreadthIn = breadthIn,
                defaultGridStepIn = gridStepIn,
                defaultOrthoLock = orthoLock,
                defaultOsnapEnabled = osnapEnabled,
                defaultRealThickness = realThickness,
                shopName = shopName,
                shopTagline = shopTagline,
                shopAddress = shopAddress,
                shopGstin = shopGstin,
                shopPhone = shopPhone,
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Settings",
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            color = AppColors.WoodDark,
        )

        // 1. Default Rates & Tax
        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("Rates & Tax Defaults")
                CompactNumberField(rateTxt, { rateTxt = it }, "Timber rate per CFT (₹)", Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactNumberField(pallaTxt, { pallaTxt = it }, "Palla rate / sq ft (₹)", Modifier.weight(1f))
                    CompactNumberField(khidkiTxt, { khidkiTxt = it }, "Khidki rate / sq ft (₹)", Modifier.weight(1f))
                }
                Text("Default GST %", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = AppColors.WoodDark)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.0, 5.0, 12.0, 18.0).forEach { pct ->
                        FilterChip(
                            selected = gstPct == pct,
                            onClick = { gstPct = pct },
                            label = { Text(if (pct == 0.0) "No GST" else "${fmtDim(pct)}%", fontSize = 11.5.sp) },
                        )
                    }
                }
            }
        }

        // 2. Default Timber Section & CAD Preferences
        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("CAD Drafting Defaults")
                Text("Default Chaukhat Section", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = AppColors.WoodDark)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CommonWoodSections.forEach { sec ->
                        val selected = widthIn == sec.widthIn && breadthIn == sec.breadthIn
                        FilterChip(
                            selected = selected,
                            onClick = {
                                widthIn = sec.widthIn
                                breadthIn = sec.breadthIn
                            },
                            label = { Text(sec.shortLabel, fontSize = 11.5.sp) },
                        )
                    }
                }
                Text("Snap Grid Step", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = AppColors.WoodDark)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1.0, 2.0, 3.0, 6.0).forEach { step ->
                        FilterChip(
                            selected = gridStepIn == step,
                            onClick = { gridStepIn = step },
                            label = { Text("${fmtDim(step)}\"", fontSize = 11.5.sp) },
                        )
                    }
                }
                SettingToggle("90° Ortho Lock by default", "Keep drawn bars straight", orthoLock) { orthoLock = it }
                SettingToggle("Object Snap (OSNAP)", "Snap to ends, mids & joints", osnapEnabled) { osnapEnabled = it }
                SettingToggle("Real-scale timber thickness", "Show solid wood width on CAD", realThickness) { realThickness = it }
            }
        }

        // 3. Shop & Invoice Details
        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                SectionHeader("Business / PDF Header")
                OutlinedTextField(
                    value = shopName,
                    onValueChange = { shopName = it },
                    label = { Text("Shop / Firm Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = shopTagline,
                    onValueChange = { shopTagline = it },
                    label = { Text("Tagline") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = shopPhone,
                    onValueChange = { shopPhone = it },
                    label = { Text("Phone Number (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = shopGstin,
                    onValueChange = { shopGstin = it },
                    label = { Text("GSTIN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = shopAddress,
                    onValueChange = { shopAddress = it },
                    label = { Text("Shop Address") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Save Button
        PillButton(
            label = "Save Settings",
            icon = Icons.Outlined.Save,
            height = 48.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = { saveAll() },
        )

        // 4. App Updates & About
        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("App Updates & About")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Sakhu Wood v${BuildConfig.VERSION_NAME}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            color = AppColors.WoodDark,
                        )
                        Text(
                            text = "Build ${BuildConfig.VERSION_CODE} • ${state.builtInDesigns.size} built-in designs • ${ShutterDesign.entries.size} shutter styles",
                            fontSize = 11.sp,
                            color = AppColors.Muted,
                        )
                    }
                }
                HorizontalDivider(color = AppColors.Border)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(
                        label = if (hasUpdate) "Update Available!" else "Check Updates",
                        icon = Icons.Outlined.SystemUpdate,
                        background = if (hasUpdate) AppColors.Accent else AppColors.WoodDark,
                        height = 42.dp,
                        modifier = Modifier.weight(1f),
                        onClick = onCheckUpdates,
                    )
                    PillButton(
                        label = "Releases",
                        background = AppColors.Warm,
                        foreground = AppColors.WoodDark,
                        borderColor = AppColors.Border,
                        height = 42.dp,
                        modifier = Modifier.weight(0.75f),
                        onClick = { AppUpdater.openUrl(context, AppUpdater.RELEASES_PAGE_URL) },
                    )
                }
                Surface(
                    color = AppColors.Warm,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AppColors.Border),
                    onClick = { onNavigate(AppScreen.CATALOGUE) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.ViewQuilt, null, tint = AppColors.WoodDark, modifier = Modifier.size(18.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Catalogue Backup & Share", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = AppColors.WoodDark)
                            Text("Export or import saved designs (.json) in Catalogue", fontSize = 10.5.sp, color = AppColors.Muted)
                        }
                    }
                }
                TextButton(
                    onClick = { showResetConfirm = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Icon(Icons.Outlined.RestartAlt, null, tint = AppColors.Accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Reset Settings to Defaults", color = AppColors.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = Color.White,
            title = { Text("Reset Settings?", fontWeight = FontWeight.Black, color = AppColors.WoodDark) },
            text = { Text("This resets rates, defaults and shop details back to built-in values. Saved catalogue designs stay untouched.") },
            confirmButton = {
                PillButton(
                    label = "Reset",
                    onClick = {
                        showResetConfirm = false
                        onReset()
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel", color = AppColors.Muted) }
            },
        )
    }
}

@Composable
private fun SettingToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = AppColors.Ink)
            Text(subtitle, fontSize = 10.5.sp, color = AppColors.Muted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = AppColors.Accent),
        )
    }
}
