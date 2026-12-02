package com.example.ui.screens

import com.example.telemetry.VehicleDataState
import com.example.telemetry.VehicleDataViewModel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TireRepair
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DriveMode
import com.example.model.OfficialCarPaint
import com.example.model.VehicleState
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.MetallicPaintOrb
import com.example.ui.components.OfficialPaintPickerDialog
import com.example.ui.components.liquidBounceClickable
import com.example.ui.components.performTactileFeedback
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberFuel
import com.example.ui.theme.AzureBright
import com.example.ui.theme.AzureContainer
import com.example.ui.theme.AzurePrimary
import com.example.ui.theme.CobaltAccent
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.GlassBorderSolid
import com.example.ui.theme.GlassFillBase
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SignalEmerald
import java.util.Locale
import kotlin.math.roundToInt

private val ALL_CN_PROVINCES = listOf(
    "京", "津", "沪", "渝", "冀", "豫", "云", "辽",
    "黑", "湘", "皖", "鲁", "新", "苏", "浙", "赣",
    "鄂", "桂", "甘", "晋", "蒙", "陕", "吉", "闽",
    "贵", "粤", "青", "藏", "川", "宁", "琼"
)

@Composable
internal fun ControlHubScreen(
    vehicle: VehicleState,
    tires: List<TireReading>,
    findCarFlashActive: Boolean,
    readings: VehicleDataState,
    realVehicle: VehicleDataViewModel,
    onUpdatePlateNumber: (String) -> Unit,
    onSelectPaintColor: (OfficialCarPaint) -> Unit,
    onToggleLock: () -> Unit,
    onToggleClimate: () -> Unit,
    onUpdateTargetTemp: (Int) -> Unit,
    onToggleTrunk: () -> Unit,
    onToggleWindows: () -> Unit,
    onToggleCharging: () -> Unit,
    onSelectDriveMode: (DriveMode) -> Unit,
    onTriggerFindCar: () -> Unit,
    onNavigateToTelemetry: () -> Unit,
) {
    val scrollState = rememberScrollState()
    val currentDriveMode = DriveMode.fromRaw(vehicle.driveMode)
    val currentPaint = OfficialCarPaint.fromId(vehicle.paintColorId)
    var showPlateDialog by remember { mutableStateOf(false) }
    var showPaintDialog by remember { mutableStateOf(false) }
    var showReadingsDialog by remember { mutableStateOf(false) }
    val canRefresh = readings.connected && !readings.paused &&
        (readings.vehicleCount <= 1 || readings.selected >= 0)
    val refreshOrConnect: () -> Unit = { if (canRefresh) realVehicle.refresh() else showReadingsDialog = true }

    if (showPlateDialog) {
        EditPlateDialog(
            currentPlate = vehicle.plateNumber,
            onDismiss = { showPlateDialog = false },
            onSave = { updated ->
                onUpdatePlateNumber(updated)
                showPlateDialog = false
            }
        )
    }

    if (showPaintDialog) {
        OfficialPaintPickerDialog(
            currentPaint = currentPaint,
            onDismiss = { showPaintDialog = false },
            onConfirm = { chosen ->
                onSelectPaintColor(chosen)
                showPaintDialog = false
            }
        )
    }

    if (showReadingsDialog) {
        VehicleConnectionDialog(readings, realVehicle, onDismiss = { showReadingsDialog = false })

    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Minimalist Header with Editable License Plate
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "UNI-K iDD · 2022款",
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color(0x99FFFFFF))
                                .border(
                                    width = 1.dp,
                                    color = AzurePrimary.copy(alpha = 0.34f),
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .liquidBounceClickable(
                                    shape = RoundedCornerShape(9.dp),
                                    onClick = { showPlateDialog = true }
                                )
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                                .testTag("edit_plate_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = vehicle.plateNumber,
                                style = MaterialTheme.typography.labelMedium,
                                color = AzurePrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "编辑车牌",
                                tint = AzurePrimary,
                                modifier = Modifier.size(12.dp)
                            )
                        }

                        Text(
                            text = "· " + readings.baseReading("totalOdometer", "${vehicle.odometerKm} km"),
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary
                        )
                    }
                }

                LiquidGlassPill(
                    accentColor = AzurePrimary,
                    onClick = { showReadingsDialog = true },
                    modifier = Modifier.testTag("hero_vehicle_management")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ManageAccounts,
                            contentDescription = null,
                            tint = AzurePrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "车辆管理",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Compact Framed Vehicle Card (164.dp sleek height) with Official Paint Customizer
            CompactVehicleCard(
                vehicle = vehicle,
                readings = readings,
                paint = currentPaint,
                findCarFlashActive = findCarFlashActive,
                onOpenPaintPicker = { showPaintDialog = true }
            )

            // Primary Quick Control Dock (4 Ergonomic One-Tap Glass Buttons)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionGlassButton(
                    icon = if (vehicle.locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    label = when (val lock = readings.lockReading(vehicle.locked)) {
                        "门锁状态不完整" -> "门锁未知"
                        "有车门已解锁" -> "有门未锁"
                        else -> lock
                    },
                    active = !vehicle.locked,
                    accentColor = if (vehicle.locked) AzurePrimary else SignalEmerald,
                    testTag = "control_lock_tile",
                    modifier = Modifier.weight(1f),
                    onClick = onToggleLock
                )
                QuickActionGlassButton(
                    icon = Icons.Filled.AcUnit,
                    label = if (vehicle.climateOn) "${vehicle.targetTempC}°C" else "空调",
                    active = vehicle.climateOn,
                    accentColor = AzurePrimary,
                    testTag = "control_climate_tile",
                    modifier = Modifier.weight(1f),
                    onClick = onToggleClimate
                )
                QuickActionGlassButton(
                    painter = painterResource(id = R.drawable.ic_widget_trunk),
                    label = readings.openingReading("trunk", "尾门", !vehicle.trunkOpen),
                    active = vehicle.trunkOpen,
                    accentColor = AzurePrimary,
                    testTag = "control_trunk_tile",
                    modifier = Modifier.weight(1f),
                    onClick = onToggleTrunk
                )
                QuickActionGlassButton(
                    icon = Icons.Filled.FlashlightOn,
                    label = if (findCarFlashActive) "鸣笛中" else "寻车",
                    active = findCarFlashActive,
                    accentColor = AmberFuel,
                    testTag = "control_find_car_tile",
                    modifier = Modifier.weight(1f),
                    onClick = onTriggerFindCar
                )
            }

            // Smooth Expanding Climate Temp Control
            AnimatedVisibility(
                visible = vehicle.climateOn,
                enter = expandVertically(spring(stiffness = Spring.StiffnessLow)) + fadeIn(tween(200)),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(tween(150))
            ) {
                ClimateGlassSlider(
                    targetTempC = vehicle.targetTempC.toInt(),
                    onTemperatureSelected = onUpdateTargetTemp
                )
            }

            // Unified Minimalist Energy & Sliding Liquid Drive Mode Card
            MinimalEnergyGlassCard(
                vehicle = vehicle,
                readings = readings,
                currentMode = currentDriveMode,
                onSelectDriveMode = onSelectDriveMode
            )

            // Compact Single-Row Sync Timestamp & Refresh Strip
            SyncStatusCompactBar(
                status = readings.syncStatusLabel(),
                refreshing = readings.busy,
                onRefresh = refreshOrConnect
            )

            // Secondary Controls Row (Windows + Smart Charging)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompactSecondaryTile(
                    icon = Icons.Filled.Window,
                    title = "车窗天窗",
                    status = readings.windowsStatus(vehicle.windowsClosed),
                    active = !vehicle.windowsClosed,
                    accentColor = CobaltAccent,
                    testTag = "control_windows_tile",
                    modifier = Modifier.weight(1f),
                    onClick = onToggleWindows
                )
                CompactSecondaryTile(
                    icon = Icons.Filled.ElectricBolt,
                    title = "智慧充电",
                    status = readings.soc.value?.let { "实际电量 $it%" }
                        ?: if (vehicle.chargingActive) "模拟充电中" else "充电设置 · 模拟",
                    active = vehicle.chargingActive,
                    accentColor = SignalEmerald,
                    testTag = "control_charge_tile",
                    modifier = Modifier.weight(1f),
                    onClick = onToggleCharging
                )
            }

            // Pure 4-Wheel TPMS & Health Glance Card (BLE Key unified in Connect tab)
            VehicleGlanceGlassCard(
                vehicle = vehicle,
                tires = tires,
                onNavigateToTelemetry = onNavigateToTelemetry
            )

            Spacer(
                Modifier
                    .navigationBarsPadding()
                    .height(120.dp)
            )
        }
    }
}

@Composable
private fun SyncStatusCompactBar(
    status: String,
    refreshing: Boolean,
    onRefresh: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sync_refresh_spin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sync_spin_angle"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(GlassFillBase)
            .border(1.dp, GlassBorderSolid, RoundedCornerShape(14.dp))
            .padding(start = 14.dp, end = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (status.endsWith("已同步")) SignalEmerald else InkMuted)
            )
            Text(
                text = status,
                style = MaterialTheme.typography.labelMedium,
                color = InkSecondary,
                maxLines = 1
            )
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .liquidBounceClickable(
                    shape = RoundedCornerShape(10.dp),
                    enabled = !refreshing,
                    onClick = onRefresh
                )
                .padding(horizontal = 10.dp, vertical = 5.dp)
                .testTag("sync_status_refresh_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = "刷新车况",
                tint = AzurePrimary,
                modifier = Modifier
                    .size(15.dp)
                    .graphicsLayer {
                        rotationZ = if (refreshing) spinAngle else 0f
                    }
            )
            Text(
                text = if (refreshing) "同步中" else "刷新",
                style = MaterialTheme.typography.labelMedium,
                color = AzurePrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun VehicleGlanceGlassCard(
    vehicle: VehicleState,
    tires: List<TireReading>,
    onNavigateToTelemetry: () -> Unit
) {
    val hasHighTire = tires.any { it.status == TirePressureStatus.HIGH }
    val hasLowTire = tires.any { it.status == TirePressureStatus.LOW }

    LiquidGlassCard(
        cornerRadius = 24.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidBounceClickable(
                    shape = RoundedCornerShape(24.dp),
                    onClick = onNavigateToTelemetry
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("home_telemetry_glance_row"),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.TireRepair,
                        contentDescription = "胎压速览",
                        tint = AzurePrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "胎压与车况",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (hasHighTire || hasLowTire) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (hasLowTire) CrimsonAlert.copy(alpha = 0.14f) else AmberContainer)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (hasLowTire) "胎压异常" else "胎压偏高",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasLowTire) CrimsonAlert else AmberFuel,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(SignalEmerald.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "健康 ${vehicle.healthScore}分 · 演示",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalEmerald,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "查看完整数据",
                        tint = InkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tires.take(4).forEach { tire ->
                    val valueColor = when {
                        (tire.status == TirePressureStatus.LOW) -> CrimsonAlert
                        (tire.status == TirePressureStatus.HIGH) -> AmberFuel
                        else -> InkPrimary
                    }
                    val pillBg = when {
                        (tire.status == TirePressureStatus.LOW) -> CrimsonAlert.copy(alpha = 0.08f)
                        (tire.status == TirePressureStatus.HIGH) -> AmberContainer.copy(alpha = 0.72f)
                        else -> Color(0x88FFFFFF)
                    }
                    val pillBorder = when {
                        (tire.status == TirePressureStatus.LOW) -> CrimsonAlert.copy(alpha = 0.28f)
                        (tire.status == TirePressureStatus.HIGH) -> AmberFuel.copy(alpha = 0.35f)
                        else -> GlassBorderSolid
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pillBg)
                            .border(0.8.dp, pillBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = tire.positionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = tire.pressureText,
                            style = MaterialTheme.typography.labelLarge,
                            color = valueColor,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditPlateDialog(
    currentPlate: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var inputText by remember(currentPlate) { mutableStateOf(currentPlate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xF5F4F9FF),
        titleContentColor = InkPrimary,
        shape = RoundedCornerShape(26.dp),
        title = {
            Text(
                text = "编辑车牌号",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { if (it.length <= 12) inputText = it.uppercase() },
                    singleLine = true,
                    label = { Text("新能源 / 燃油车牌号") },
                    placeholder = { Text("例如：陕A·D8862") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AzurePrimary,
                        focusedLabelColor = AzurePrimary,
                        cursorColor = AzurePrimary,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color(0xCCFFFFFF)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plate_number_input")
                )

                Text(
                    text = "选择省份简称（全国 31 省市）",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ALL_CN_PROVINCES.forEach { province ->
                        val active = inputText.startsWith(province)
                        Box(
                            modifier = Modifier
                                .size(width = 34.dp, height = 32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (active) AzurePrimary.copy(alpha = 0.18f)
                                    else Color(0xB3FFFFFF)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (active) AzurePrimary else Color(0x260F172A),
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .liquidBounceClickable(
                                    shape = RoundedCornerShape(9.dp),
                                    onClick = {
                                        val rest = if (inputText.isNotEmpty() && inputText[0].code > 127) {
                                            inputText.drop(1)
                                        } else {
                                            inputText
                                        }
                                        inputText = province + rest
                                    }
                                )
                                .testTag("province_chip_$province"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = province,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) AzurePrimary else InkPrimary,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(inputText) },
                enabled = inputText.isNotBlank(),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AzurePrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("plate_save_button")
            ) {
                Text("保存", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = InkSecondary)
            }
        }
    )
}

@Composable
private fun CompactVehicleCard(
    vehicle: VehicleState,
    readings: VehicleDataState,
    paint: OfficialCarPaint,
    findCarFlashActive: Boolean,
    onOpenPaintPicker: () -> Unit
) {
    val range = readings.energyMetrics().displayRangeKm ?: vehicle.totalRangeKm.toDouble().takeIf { readings.showSampleReadings }
    val lock = readings.lockReading(vehicle.locked)
    val cabinTemp = readings.baseReading("vehicleTemperature", "${vehicle.cabinTempC} °C")

    LiquidGlassCard(
        cornerRadius = 24.dp,
        active = findCarFlashActive,
        accentColor = if (findCarFlashActive) AmberFuel else AzurePrimary,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Unobstructed Bright-Studio Vehicle Showcase (100% full body & tires visible!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .background(Color(0xFFD5E5FA))
            ) {
                Crossfade(
                    targetState = paint,
                    animationSpec = tween(durationMillis = 320),
                    label = "hero_car_paint_crossfade"
                ) { activePaint ->
                    Image(
                        painter = painterResource(id = activePaint.heroDrawableRes),
                        contentDescription = "${stringResource(R.string.vehicle_model_2022)} ${activePaint.labelZh}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Bright Frosted Official Paint Swatch Pill (Top-Right negative sky space)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xEBFFFFFF))
                        .border(1.dp, GlassBorderSolid, CircleShape)
                        .liquidBounceClickable(
                            shape = CircleShape,
                            onClick = onOpenPaintPicker
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("hero_paint_picker_chip"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    MetallicPaintOrb(
                        paint = paint,
                        sizeDp = 11f
                    )
                    Text(
                        text = paint.labelZh,
                        style = MaterialTheme.typography.labelSmall,
                        color = InkPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = "切换官方车漆",
                        tint = AzurePrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }

                if (findCarFlashActive) {
                    val infiniteTransition = rememberInfiniteTransition(label = "find_car_aura")
                    val flashAlpha by infiniteTransition.animateFloat(
                        initialValue = 0.04f,
                        targetValue = 0.34f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(360, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "flash_alpha"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        AmberFuel.copy(alpha = flashAlpha),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }
            }

            // Dedicated Bottom Telemetry Bar (cleanly below the car — zero overlap with body/wheels)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xEBFFFFFF))
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val dotColor by animateColorAsState(
                        targetValue = if (lock == "四门已锁" || lock == "已落锁") AzurePrimary else InkMuted,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "lock_dot"
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = "$lock · 车内 $cabinTemp",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = range.asQuantity(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = InkPrimary
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = if (range == null) "" else "km",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionGlassButton(
    icon: ImageVector? = null,
    painter: Painter? = null,
    label: String,
    active: Boolean,
    accentColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val iconTint by animateColorAsState(
        targetValue = if (active) accentColor else InkPrimary,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "quick_icon_tint"
    )
    val badgeFill by animateColorAsState(
        targetValue = if (active) accentColor.copy(alpha = 0.20f) else Color(0x88FFFFFF),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "quick_badge_fill"
    )

    LiquidGlassCard(
        cornerRadius = 21.dp,
        active = active,
        accentColor = accentColor,
        modifier = modifier
            .height(78.dp)
            .liquidBounceClickable(
                shape = RoundedCornerShape(21.dp),
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(badgeFill)
                    .border(
                        width = 0.8.dp,
                        color = if (active) accentColor.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.9f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (painter != null) {
                    Icon(
                        painter = painter,
                        contentDescription = label,
                        tint = iconTint,
                        modifier = Modifier.size(19.dp)
                    )
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = iconTint,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MinimalEnergyGlassCard(
    vehicle: VehicleState,
    readings: VehicleDataState,
    currentMode: DriveMode,
    onSelectDriveMode: (DriveMode) -> Unit
) {
    val metrics = readings.energyMetrics()
    val evProgress by animateFloatAsState(
        targetValue = if (readings.showSampleReadings) vehicle.evBatteryPercent.coerceIn(0, 100) / 100f else metrics.electricProgress,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "ev_progress"
    )
    val fuelProgress by animateFloatAsState(
        targetValue = if (readings.showSampleReadings) vehicle.fuelPercent.coerceIn(0, 100) / 100f else metrics.fuelProgress,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "fuel_progress"
    )
    val context = LocalContext.current
    val view = LocalView.current

    LiquidGlassCard(
        cornerRadius = 24.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = AzurePrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "纯电 " + readings.electricRange(vehicle.evRangeKm),
                                style = MaterialTheme.typography.labelMedium,
                                color = InkSecondary
                            )
                        }

                    }
                    Spacer(Modifier.height(7.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color(0x220284C7))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(evProgress)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(listOf(AzurePrimary, AzureBright))
                                )
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (readings.showSampleReadings) "续航占比 ${vehicle.evBatteryPercent}%" else metrics.electricShareText,
                        style = MaterialTheme.typography.labelLarge,
                        color = AzurePrimary,
                        fontWeight = FontWeight.Bold
                    )
                    if (!readings.showSampleReadings) {
                        Text(metrics.electricCapacityText,
                            style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.LocalGasStation,
                                contentDescription = null,
                                tint = AmberFuel,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "燃油 " + readings.baseReading("remainedOilMile", "${vehicle.fuelRangeKm} km"),
                                style = MaterialTheme.typography.labelMedium,
                                color = InkSecondary
                            )
                        }

                    }
                    Spacer(Modifier.height(7.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color(0x22D97706))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fuelProgress)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(listOf(AmberFuel, Color(0xFFF59E0B)))
                                )
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (readings.showSampleReadings) "油量估算 ${vehicle.fuelPercent}%" else metrics.fuelShareText,
                        style = MaterialTheme.typography.labelLarge,
                        color = AmberFuel,
                        fontWeight = FontWeight.Bold
                    )
                    if (!readings.showSampleReadings) {
                        Text(metrics.fuelTankText,
                            style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    }
                }
            }

            // Compact single-line SOC line: shows actual reading if synced, or 1-line muted hint (zero whitespace bloat)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (readings.soc.value != null) {
                        "实际电量 (SOC) ${readings.soc.value}%"
                    } else {
                        "实际电量 (SOC) · 暂未收到读数"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = if (readings.soc.value != null) InkSecondary else InkMuted,
                    maxLines = 1
                )
                Text(
                    text = "NEDC 纯电参考 130 km",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = InkMuted,
                    maxLines = 1
                )
            }

            // Physically Sliding Liquid Glass Drive Mode Capsule
            val modes = DriveMode.entries
            val selectedIndex = modes.indexOf(currentMode).coerceAtLeast(0)

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(Color(0x160F172A))
                    .border(0.8.dp, Color(0x66FFFFFF), RoundedCornerShape(15.dp))
                    .padding(3.dp)
            ) {
                val segmentWidth = maxWidth / modes.size
                val indicatorOffset by animateDpAsState(
                    targetValue = segmentWidth * selectedIndex,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "drive_mode_slide"
                )

                // Gliding Liquid Glass Lens Pill
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(segmentWidth)
                        .fillMaxHeight()
                        .shadow(
                            elevation = 5.dp,
                            shape = RoundedCornerShape(12.dp),
                            ambientColor = AzurePrimary.copy(alpha = 0.22f),
                            spotColor = Color(0x1F0F172A)
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xF5FFFFFF), Color(0xDCEAF4FE))
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                listOf(Color.White, AzurePrimary.copy(alpha = 0.35f))
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    modes.forEach { mode ->
                        val selected = mode == currentMode
                        val modeInteraction = remember { MutableInteractionSource() }
                        val modePressed by modeInteraction.collectIsPressedAsState()
                        val labelColor by animateColorAsState(
                            targetValue = if (selected) AzurePrimary else InkSecondary,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "mode_label_color"
                        )
                        val modeScale by animateFloatAsState(
                            targetValue = if (modePressed) 0.92f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "mode_press_scale"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    interactionSource = modeInteraction,
                                    indication = ripple(
                                        bounded = true,
                                        color = AzureBright.copy(alpha = 0.25f)
                                    ),
                                    onClick = {
                                        if (!selected) {
                                            performTactileFeedback(
                                                context = context,
                                                view = view,
                                                strong = true
                                            )
                                            onSelectDriveMode(mode)
                                        } else {
                                            performTactileFeedback(
                                                context = context,
                                                view = view,
                                                strong = false
                                            )
                                        }
                                    }
                                )
                                .graphicsLayer {
                                    scaleX = modeScale
                                    scaleY = modeScale
                                }
                                .testTag("drive_mode_${mode.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.labelZh,
                                style = MaterialTheme.typography.labelMedium,
                                color = labelColor,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSecondaryTile(
    icon: ImageVector,
    title: String,
    status: String,
    active: Boolean,
    accentColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tint by animateColorAsState(
        targetValue = if (active) accentColor else InkPrimary,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "secondary_tint"
    )

    LiquidGlassCard(
        cornerRadius = 21.dp,
        active = active,
        accentColor = accentColor,
        modifier = modifier
            .height(72.dp)
            .liquidBounceClickable(
                shape = RoundedCornerShape(21.dp),
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (active) accentColor.copy(alpha = 0.20f)
                        else Color(0x88FFFFFF)
                    )
                    .border(
                        width = 0.8.dp,
                        color = if (active) accentColor.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) accentColor else InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ClimateGlassSlider(
    targetTempC: Int,
    onTemperatureSelected: (Int) -> Unit
) {
    var sliderTemp by remember(targetTempC) { mutableFloatStateOf(targetTempC.toFloat()) }

    LiquidGlassCard(
        cornerRadius = 22.dp,
        active = true,
        accentColor = AzurePrimary,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "空调温度",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkPrimary
                )
                Text(
                    text = "${sliderTemp.roundToInt()}°C",
                    style = MaterialTheme.typography.titleMedium,
                    color = AzurePrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            Slider(
                value = sliderTemp,
                onValueChange = { sliderTemp = it },
                onValueChangeFinished = { onTemperatureSelected(sliderTemp.roundToInt()) },
                valueRange = 16f..30f,
                steps = 13,
                colors = SliderDefaults.colors(
                    thumbColor = AzurePrimary,
                    activeTrackColor = AzurePrimary,
                    inactiveTrackColor = InkMuted.copy(alpha = 0.3f)
                ),
                modifier = Modifier.testTag("climate_temp_slider")
            )
        }
    }
}
