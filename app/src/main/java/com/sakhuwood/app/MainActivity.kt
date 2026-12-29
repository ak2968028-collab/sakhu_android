package com.sakhuwood.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ViewQuilt
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewQuilt
import androidx.compose.material3.IconButton
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.sakhuwood.app.ui.components.UpdateDialog
import com.sakhuwood.app.update.AppUpdater
import com.sakhuwood.app.update.UpdateState
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakhuwood.app.cad.formatRate
import com.sakhuwood.app.data.ShopInfo
import com.sakhuwood.app.model.AppScreen
import com.sakhuwood.app.state.AppViewModel
import com.sakhuwood.app.ui.screens.CatalogueScreen
import com.sakhuwood.app.ui.screens.DrawScreen
import com.sakhuwood.app.ui.screens.HomeScreen
import com.sakhuwood.app.ui.screens.MapScreen
import com.sakhuwood.app.ui.screens.PallaSheet
import com.sakhuwood.app.ui.screens.QuotationScreen
import com.sakhuwood.app.ui.screens.SettingsScreen
import com.sakhuwood.app.ui.screens.SingleWoodCalcSheet
import com.sakhuwood.app.ui.components.woodGrain
import com.sakhuwood.app.ui.theme.AppColors
import com.sakhuwood.app.ui.theme.SakhuWoodTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SakhuWoodTheme {
                SakhuApp(vm)
            }
        }
    }
}

@Composable
private fun SakhuApp(vm: AppViewModel) {
    val state by vm.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showHomeSingleCalc by remember { mutableStateOf(false) }
    var showPalla by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    fun checkUpdates(manual: Boolean) {
        if (updateState is UpdateState.Checking) return
        if (manual) updateState = UpdateState.Checking
        scope.launch {
            val result = AppUpdater.checkForUpdate(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
            when (result) {
                is UpdateState.Available -> {
                    updateState = result
                    showUpdateDialog = true
                }
                UpdateState.UpToDate -> {
                    updateState = UpdateState.UpToDate
                    if (manual) vm.showToast("App is up to date (v${BuildConfig.VERSION_NAME})")
                }
                is UpdateState.Error -> {
                    if (manual) {
                        updateState = result
                        showUpdateDialog = true
                    } else {
                        updateState = UpdateState.Idle
                    }
                }
                else -> Unit
            }
        }
    }

    // Silent update check on startup
    LaunchedEffect(Unit) {
        checkUpdates(manual = false)
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearToast()
    }

    // Hardware back returns to Home from any inner screen
    BackHandler(enabled = state.screen != AppScreen.HOME) {
        vm.navigate(AppScreen.HOME)
    }

    val isFullPageDraw = state.screen == AppScreen.DRAW
    val itemCount = state.combinedItems.size

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Bg)
            .safeDrawingPadding(),
        containerColor = AppColors.Bg,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = AppColors.WoodDark,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(12.dp),
                )
            }
        },
        topBar = {
            if (!isFullPageDraw) {
                Surface(color = AppColors.WoodDark, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.woodGrain()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(listOf(AppColors.Gold, AppColors.WoodLight))
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "SW",
                                    color = AppColors.WoodDark,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.8.sp,
                                )
                            }
                            Spacer(Modifier.width(9.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = state.settings.shopName,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Desi Sakhu • Real-Scale CAD & Quotation",
                                    fontSize = 10.sp,
                                    color = AppColors.Gold,
                                    maxLines = 1,
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                color = Color.Black.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(99.dp),
                            ) {
                                Text(
                                    text = "₹${formatRate(state.ratePerCft)}/cft",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AppColors.Peach,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                            IconButton(
                                onClick = { vm.navigate(AppScreen.SETTINGS) },
                                modifier = Modifier.size(36.dp),
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (updateState is UpdateState.Available) {
                                            Badge(containerColor = AppColors.Accent)
                                        }
                                    },
                                ) {
                                    Icon(
                                        Icons.Outlined.Settings,
                                        contentDescription = "Settings",
                                        tint = if (state.screen == AppScreen.SETTINGS) AppColors.Gold else Color.White,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = AppColors.Gold.copy(alpha = 0.6f), thickness = 1.dp)
                    }
                }
            }
        },
        bottomBar = {
            if (!isFullPageDraw) {
                Surface(color = Color.White, shadowElevation = 12.dp) {
                    Column {
                        HorizontalDivider(color = AppColors.Border, thickness = 0.8.dp)
                        NavigationBar(
                            containerColor = Color.White,
                            tonalElevation = 0.dp,
                            modifier = Modifier.height(74.dp),
                        ) {
                            val navColors = NavigationBarItemDefaults.colors(
                                selectedIconColor = AppColors.Accent,
                                selectedTextColor = AppColors.Accent,
                                indicatorColor = AppColors.Warm,
                                unselectedIconColor = AppColors.Muted,
                                unselectedTextColor = AppColors.WoodDark,
                            )
                            NavigationBarItem(
                                selected = state.screen == AppScreen.HOME,
                                onClick = { vm.navigate(AppScreen.HOME) },
                                icon = { Icon(if (state.screen == AppScreen.HOME) Icons.Filled.Home else Icons.Outlined.Home, "Home") },
                                label = { Text("Home", fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                                colors = navColors,
                            )
                            NavigationBarItem(
                                selected = false,
                                onClick = { vm.navigate(AppScreen.DRAW) },
                                icon = { Icon(Icons.Outlined.Edit, "Draw") },
                                label = { Text("CAD", fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                                colors = navColors,
                            )
                            NavigationBarItem(
                                selected = state.screen == AppScreen.QUOTE,
                                onClick = { vm.navigate(AppScreen.QUOTE) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (itemCount > 0) {
                                                Badge(containerColor = AppColors.Accent) {
                                                    Text("$itemCount", color = Color.White, fontSize = 9.sp)
                                                }
                                            }
                                        },
                                    ) {
                                        Icon(if (state.screen == AppScreen.QUOTE) Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong, "Quote")
                                    }
                                },
                                label = { Text("Quote", fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                                colors = navColors,
                            )
                            NavigationBarItem(
                                selected = state.screen == AppScreen.CATALOGUE,
                                onClick = { vm.navigate(AppScreen.CATALOGUE) },
                                icon = { Icon(if (state.screen == AppScreen.CATALOGUE) Icons.Filled.ViewQuilt else Icons.Outlined.ViewQuilt, "Catalogue") },
                                label = { Text("Catalogue", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                colors = navColors,
                            )
                            NavigationBarItem(
                                selected = state.screen == AppScreen.MAP,
                                onClick = { vm.navigate(AppScreen.MAP) },
                                icon = { Icon(if (state.screen == AppScreen.MAP) Icons.Filled.LocationOn else Icons.Outlined.LocationOn, "Map") },
                                label = { Text("Map", fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                                colors = navColors,
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (state.screen) {
                AppScreen.HOME -> HomeScreen(
                    state = state,
                    onOpenDraw = { vm.navigate(AppScreen.DRAW) },
                    onSelectProduct = { p ->
                        if (p.openSingleCalc) {
                            showHomeSingleCalc = true
                        } else {
                            vm.openPresetInDraw(p.template, p.widthIn, p.breadthIn, openSingleCalc = false)
                        }
                    },
                    onNavigate = vm::navigate,
                    onOpenSingleCalc = { showHomeSingleCalc = true },
                    onChangeRate = vm::setRate,
                    onOpenTemplate = { template ->
                        vm.openPresetInDraw(template, state.cad.widthIn, state.cad.breadthIn)
                    },
                    onToast = vm::showToast,
                    onOpenPalla = { showPalla = true },
                    onCheckUpdates = {
                        if (updateState is UpdateState.Available) {
                            showUpdateDialog = true
                        } else {
                            checkUpdates(manual = true)
                        }
                    },
                    hasUpdate = updateState is UpdateState.Available,
                )

                AppScreen.DRAW -> DrawScreen(
                    state = state,
                    vm = vm,
                    onBack = { vm.navigate(AppScreen.HOME) },
                    onOpenQuote = { vm.navigate(AppScreen.QUOTE) },
                )

                AppScreen.QUOTE -> QuotationScreen(
                    state = state,
                    vm = vm,
                    onOpenDraw = { vm.navigate(AppScreen.DRAW) },
                    onOpenPalla = { showPalla = true },
                )

                AppScreen.CATALOGUE -> CatalogueScreen(state = state, vm = vm)

                AppScreen.MAP -> MapScreen(onToast = vm::showToast)

                AppScreen.SETTINGS -> SettingsScreen(
                    state = state,
                    onSave = vm::saveSettings,
                    onReset = vm::resetSettings,
                    onCheckUpdates = {
                        if (updateState is UpdateState.Available) {
                            showUpdateDialog = true
                        } else {
                            checkUpdates(manual = true)
                        }
                    },
                    hasUpdate = updateState is UpdateState.Available,
                    onNavigate = vm::navigate,
                )
            }
        }
    }

    if (showPalla) {
        PallaSheet(
            initialRate = state.pallaRate,
            onAdd = { spec, qty, remark ->
                showPalla = false
                vm.addPalla(spec, qty, remark)
            },
            onDismiss = { showPalla = false },
        )
    }

    if (showHomeSingleCalc) {
        SingleWoodCalcSheet(
            ratePerCft = state.ratePerCft,
            initialW = state.cad.widthIn,
            initialB = state.cad.breadthIn,
            onAdd = { ft, inch, w, b, q ->
                showHomeSingleCalc = false
                vm.addSingleWoodItem(ft, inch, w, b, q)
            },
            onDismiss = { showHomeSingleCalc = false },
        )
    }

    if (showUpdateDialog) {
        UpdateDialog(
            state = updateState,
            onDownload = { info ->
                showUpdateDialog = false
                AppUpdater.openUrl(context, info.apkUrl)
            },
            onRetry = { checkUpdates(manual = true) },
            onOpenReleases = { url -> AppUpdater.openUrl(context, url ?: AppUpdater.RELEASES_PAGE_URL) },
            onDismiss = { showUpdateDialog = false },
        )
    }
}
