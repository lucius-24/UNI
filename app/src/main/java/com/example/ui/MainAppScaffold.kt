package com.example.ui

import com.example.telemetry.VehicleDataViewModel
import com.example.ui.screens.tireReadings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.BluetoothConnected
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.performTactileFeedback
import com.example.ui.screens.BleKeyScreen
import com.example.ui.screens.ControlHubScreen
import com.example.ui.screens.TelemetryScreen
import com.example.ui.theme.AzureBright
import com.example.ui.theme.AzureContainer
import com.example.ui.theme.AzurePrimary
import com.example.ui.theme.DockBottomScrimEnd
import com.example.ui.theme.DockFillGlass
import com.example.ui.theme.DockShadowColor
import com.example.ui.theme.GlassBorderSolid
import com.example.ui.theme.InkSecondary
import com.example.viewmodel.GarageViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class GarageTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CONTROL("control_hub", R.string.nav_control, Icons.Filled.DirectionsCar, Icons.Outlined.DirectionsCar),
    TELEMETRY("telemetry", R.string.nav_telemetry, Icons.Filled.Speed, Icons.Outlined.Speed),
    BLE_KEY("ble_key", R.string.nav_ble_key, Icons.Filled.BluetoothConnected, Icons.Outlined.BluetoothConnected)
}

@Composable
fun MainAppScaffold(
    viewModel: GarageViewModel,
    realVehicle: VehicleDataViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    var selectedTab by rememberSaveable { mutableStateOf(GarageTab.CONTROL) }
    var showDemoBanner by rememberSaveable { mutableStateOf(true) }

    BackHandler(enabled = selectedTab != GarageTab.CONTROL) {
        selectedTab = GarageTab.CONTROL
    }

    val vehicle by viewModel.vehicleState.collectAsStateWithLifecycle()
    val unlockLogs by viewModel.unlockLogs.collectAsStateWithLifecycle()
    val bleState by viewModel.bleState.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val findCarFlashActive by viewModel.findCarFlashActive.collectAsStateWithLifecycle()
    val readings by realVehicle.state.collectAsStateWithLifecycle()
    val tires = readings.tireReadings(viewModel.tireStatuses)
    val diagnosticScanning by viewModel.diagnosticScanning.collectAsStateWithLifecycle()
    val diagnosticProgress by viewModel.diagnosticProgress.collectAsStateWithLifecycle()
    val diagnosticItems by viewModel.diagnosticItems.collectAsStateWithLifecycle()
    val widgetPinnedOnDesktop by viewModel.widgetPinnedOnDesktop.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeFeedback()
    }

    LiquidGlassBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 700.dp
            val dockOcclusionPx = with(LocalDensity.current) {
                if (useNavRail) 0f else 72.dp.toPx() + WindowInsets.navigationBars.getBottom(this)
            }

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = Color(0x9EFFFFFF),
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        Spacer(Modifier.height(20.dp))
                        GarageTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = AzurePrimary,
                                    selectedTextColor = AzurePrimary,
                                    indicatorColor = AzurePrimary.copy(alpha = 0.16f),
                                    unselectedIconColor = InkSecondary,
                                    unselectedTextColor = InkSecondary
                                ),
                                modifier = Modifier.testTag("nav_rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .statusBarsPadding()
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Compact 28dp Dismissible Global Demo Mode Hint Bar
                        AnimatedVisibility(
                            visible = showDemoBanner,
                            enter = expandVertically() + fadeIn(tween(180)),
                            exit = shrinkVertically() + fadeOut(tween(150))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 4.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AzureContainer.copy(alpha = 0.85f))
                                    .border(
                                        width = 0.8.dp,
                                        color = AzurePrimary.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .padding(start = 10.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Info,
                                        contentDescription = null,
                                        tint = AzurePrimary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = when {
                                            readings.connected -> "实车数据已连接，控车操作为模拟演示"
                                            readings.restoring -> "正在恢复实车车况"
                                            else -> "未连接实车，当前显示演示车况"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = AzurePrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .clickable { showDemoBanner = false }
                                        .testTag("dismiss_demo_banner_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "关闭演示提示",
                                        tint = AzurePrimary.copy(alpha = 0.78f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }

                        val pagerState = rememberPagerState(
                            initialPage = selectedTab.ordinal,
                            pageCount = { GarageTab.entries.size }
                        )
                        LaunchedEffect(selectedTab) {
                            if (pagerState.currentPage != selectedTab.ordinal) {
                                pagerState.animateScrollToPage(
                                    page = selectedTab.ordinal,
                                    animationSpec = tween(
                                        durationMillis = 200,
                                        easing = FastOutSlowInEasing
                                    )
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .drawWithContent {
                                    clipRect(bottom = (size.height - dockOcclusionPx).coerceAtLeast(0f)) {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 2,
                                userScrollEnabled = false,
                                modifier = Modifier.fillMaxSize()
                            ) { page ->
                                when (GarageTab.entries[page]) {
                                    GarageTab.CONTROL -> ControlHubScreen(
                                        vehicle = vehicle,
                                        tires = tires,
                                        findCarFlashActive = findCarFlashActive,
                                        readings = readings,
                                        realVehicle = realVehicle,
                                        onUpdatePlateNumber = viewModel::updatePlateNumber,
                                        onSelectPaintColor = viewModel::updatePaintColor,
                                        onToggleLock = viewModel::toggleLock,
                                        onToggleClimate = viewModel::toggleClimate,
                                        onUpdateTargetTemp = viewModel::updateTargetTemp,
                                        onToggleTrunk = viewModel::toggleTrunk,
                                        onToggleWindows = viewModel::toggleWindows,
                                        onToggleCharging = viewModel::toggleCharging,
                                        onSelectDriveMode = viewModel::setDriveMode,
                                        onTriggerFindCar = viewModel::triggerFindCar,
                                        onNavigateToTelemetry = { selectedTab = GarageTab.TELEMETRY },
                                    )

                                    GarageTab.TELEMETRY -> TelemetryScreen(
                                        vehicle = vehicle,
                                        readings = readings,
                                        tires = tires,
                                        diagnosticItems = diagnosticItems,
                                        diagnosticScanning = diagnosticScanning,
                                        diagnosticProgress = diagnosticProgress,
                                        onRunDiagnosticScan = viewModel::runDiagnosticScan
                                    )

                                    GarageTab.BLE_KEY -> BleKeyScreen(
                                        vehicle = vehicle,
                                        readings = readings,
                                        bleState = bleState,
                                        requiredPermissions = viewModel.bleManager.requiredPermissions(),
                                        unlockLogs = unlockLogs,
                                        widgetPinnedOnDesktop = widgetPinnedOnDesktop,
                                        onPinWidget = viewModel::pinDesktopWidget,
                                        onPermissionsUpdated = viewModel::onBlePermissionsUpdated,
                                        onToggleScan = viewModel::toggleBleScanning,
                                        onBindDevice = viewModel::bindBleDevice,
                                        onUnbindDevice = viewModel::unbindBleDevice,
                                        onSetAutoUnlock = viewModel::setBleAutoUnlock,
                                        onSetAutoLock = viewModel::setBleAutoLock,
                                        onSetWelcomeLight = viewModel::setBleWelcomeLight,
                                        onSetRssiThreshold = viewModel::setBleRssiThreshold
                                    )
                                }
                            }
                        }
                    }

                    // Non-interactive 108dp Bottom Fade Scrim (transparent -> rgba(232,238,255,0.94))
                    // Placed above scrollable content and below the floating dock to prevent text bleed-through.
                    if (!useNavRail) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .height(108.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Transparent,
                                            0.33f to DockBottomScrimEnd,
                                            1.0f to DockBottomScrimEnd
                                        )
                                    )
                                )
                        )
                        // Solid fill behind system gesture nav bar so bottom edge stays clean
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(DockBottomScrimEnd)
                                .navigationBarsPadding()
                        )
                    }

                    // Crisp Snackbar floating above the glass dock
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(
                                start = 20.dp,
                                end = 20.dp,
                                bottom = if (useNavRail) 20.dp else 94.dp
                            )
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            shape = RoundedCornerShape(16.dp),
                            containerColor = Color(0xEB0F172A),
                            contentColor = Color.White,
                            actionColor = Color(0xFF7DD3FC)
                        )
                    }

                    // High-Opacity Floating Frosted Capsule Dock with Sliding Lens
                    if (!useNavRail) {
                        LiquidGlassBottomDock(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 24.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassBottomDock(
    selectedTab: GarageTab,
    onSelectTab: (GarageTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val dockShape = RoundedCornerShape(32.dp)
    val pillShape = RoundedCornerShape(26.dp)
    val tabs = GarageTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val currentTabState by rememberUpdatedState(selectedTab)
    val onSelectTabState by rememberUpdatedState(onSelectTab)

    var isDragging by remember { mutableStateOf(false) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }

    // Optical liquid pulse when switching or tapping tabs
    val lensPulse = remember { Animatable(1f) }
    LaunchedEffect(selectedTab) {
        lensPulse.animateTo(
            targetValue = 1.07f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessHigh
            )
        )
        lensPulse.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    val dragLensScale by animateFloatAsState(
        targetValue = if (isDragging) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "dock_drag_lens_scale"
    )

    BoxWithConstraints(
        modifier = modifier
            .widthIn(max = 336.dp)
            .fillMaxWidth()
            .height(60.dp)
            .shadow(
                elevation = 14.dp,
                shape = dockShape,
                ambientColor = DockShadowColor,
                spotColor = Color(0x180F172A)
            )
            .clip(dockShape)
            .background(DockFillGlass)
            .border(
                width = 1.dp,
                color = GlassBorderSolid,
                shape = dockShape
            )
            .padding(5.dp)
    ) {
        val tabWidth = maxWidth / tabs.size
        val tabWidthPx = with(density) { tabWidth.toPx() }
        val maxOffsetPx = (tabWidthPx * (tabs.size - 1)).coerceAtLeast(0f)

        val animatedLensOffset by animateDpAsState(
            targetValue = tabWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "dock_lens_slide"
        )
        val animatedLensOffsetPx = with(density) { animatedLensOffset.toPx() }

        // Physically Gliding Frosted Lens Indicator (tracks finger on drag + blooms on switch)
        val combinedScale = (lensPulse.value * dragLensScale).coerceAtMost(1.10f)
        Box(
            modifier = Modifier
                .offset {
                    val x = if (isDragging) dragOffsetPx else animatedLensOffsetPx
                    IntOffset(x = x.roundToInt(), y = 0)
                }
                .width(tabWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    scaleX = combinedScale
                    scaleY = if (isDragging) 1.06f else lensPulse.value
                }
                .clip(pillShape)
                .background(if (isDragging) Color(0xFFD6EAFF) else AzureContainer)
                .border(
                    width = 1.dp,
                    color = AzurePrimary.copy(alpha = if (isDragging) 0.36f else 0.18f),
                    shape = pillShape
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(tabWidthPx, maxOffsetPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            val initial = (startOffset.x - tabWidthPx / 2f).coerceIn(0f, maxOffsetPx)
                            dragOffsetPx = initial
                            performTactileFeedback(context = context, view = view, strong = false)
                        },
                        onDragEnd = {
                            isDragging = false
                        },
                        onDragCancel = {
                            isDragging = false
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(0f, maxOffsetPx)
                            val targetIdx = ((dragOffsetPx + tabWidthPx / 2f) / tabWidthPx)
                                .toInt()
                                .coerceIn(0, tabs.lastIndex)
                            val targetTab = tabs[targetIdx]
                            if (targetTab != currentTabState) {
                                performTactileFeedback(context = context, view = view, strong = true)
                                onSelectTabState(targetTab)
                            }
                        }
                    )
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val selected = tab == selectedTab
                val label = stringResource(tab.labelRes)
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()

                val contentTint by animateColorAsState(
                    targetValue = if (selected) AzurePrimary else InkSecondary,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dock_tint"
                )
                val tabPressScale by animateFloatAsState(
                    targetValue = when {
                        isPressed -> 0.91f
                        selected -> 1.03f
                        else -> 1f
                    },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "dock_tab_press_scale"
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(pillShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(
                                bounded = true,
                                color = AzureBright.copy(alpha = 0.28f)
                            ),
                            onClick = {
                                if (!selected) {
                                    performTactileFeedback(
                                        context = context,
                                        view = view,
                                        strong = true
                                    )
                                    onSelectTab(tab)
                                } else {
                                    performTactileFeedback(
                                        context = context,
                                        view = view,
                                        strong = false
                                    )
                                    scope.launch {
                                        lensPulse.animateTo(
                                            targetValue = 1.05f,
                                            animationSpec = spring(stiffness = Spring.StiffnessHigh)
                                        )
                                        lensPulse.animateTo(
                                            targetValue = 1f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                }
                            }
                        )
                        .graphicsLayer {
                            scaleX = tabPressScale
                            scaleY = tabPressScale
                        }
                        .testTag("nav_tab_${tab.route}"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = label,
                        tint = contentTint,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = contentTint,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
