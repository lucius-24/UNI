package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.model.BleProximityZone
import com.example.model.BleScannerState
import com.example.model.OfficialCarPaint
import com.example.model.ScannedBleDevice
import com.example.model.UnlockLog
import com.example.model.VehicleState
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.liquidBounceClickable
import com.example.ui.components.performTactileFeedback
import com.example.ui.theme.AmberFuel
import com.example.ui.theme.AzureBright
import com.example.ui.theme.AzureContainer
import com.example.ui.theme.AzurePrimary
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.GlassBorderSolid
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SignalEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class UnlockSensitivityTier(
    val label: String,
    val rssiDbm: Int
) {
    NEAR("近（约1m）", -52),
    MEDIUM("适中（约2m）", -62),
    FAR("远（约3.5m）", -74);

    companion object {
        fun fromRssi(rssiDbm: Int): UnlockSensitivityTier = when {
            rssiDbm >= -57 -> NEAR
            rssiDbm >= -68 -> MEDIUM
            else -> FAR
        }
    }
}

@Composable
fun BleKeyScreen(
    vehicle: VehicleState,
    bleState: BleScannerState,
    requiredPermissions: Array<String>,
    unlockLogs: List<UnlockLog>,
    findCarFlashActive: Boolean,
    widgetPinnedOnDesktop: Boolean,
    onToggleLock: () -> Unit,
    onToggleClimate: () -> Unit,
    onToggleTrunk: () -> Unit,
    onTriggerFindCar: () -> Unit,
    onPinWidget: () -> Unit,
    onPermissionsUpdated: () -> Unit,
    onToggleScan: () -> Unit,
    onBindDevice: (ScannedBleDevice) -> Unit,
    onUnbindDevice: () -> Unit,
    onSetAutoUnlock: (Boolean) -> Unit,
    onSetAutoLock: (Boolean) -> Unit,
    onSetWelcomeLight: (Boolean) -> Unit,
    onSetRssiThreshold: (Int) -> Unit
) {
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        onPermissionsUpdated()
    }

    val scrollState = rememberScrollState()
    val inUnlockRange = bleState.zone == BleProximityZone.UNLOCK_ZONE
    val hasBoundDevice = vehicle.boundBleDeviceAddress.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Minimalist Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "桌面与蓝牙互联",
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "快捷控车小组件 · 靠近自动解锁",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary
                    )
                }

                LiquidGlassPill(
                    active = inUnlockRange,
                    accentColor = if (inUnlockRange) SignalEmerald else AzurePrimary
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        inUnlockRange -> SignalEmerald
                                        bleState.scanning -> AzurePrimary
                                        else -> InkMuted
                                    }
                                )
                        )
                        Text(
                            text = when {
                                inUnlockRange -> "近场已连"
                                bleState.scanning -> "扫描中"
                                else -> "待机"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = InkPrimary
                        )
                    }
                }
            }

            // Section 1: Compact Refined Liquid Glass Desktop Widget Studio
            CompactWidgetStudioCard(
                vehicle = vehicle,
                findCarFlashActive = findCarFlashActive,
                widgetPinnedOnDesktop = widgetPinnedOnDesktop,
                onToggleLock = onToggleLock,
                onToggleClimate = onToggleClimate,
                onToggleTrunk = onToggleTrunk,
                onTriggerFindCar = onTriggerFindCar,
                onPinWidget = onPinWidget
            )

            // Section 2: BLE Proximity Radar & Controls
            LiquidGlassCard(
                cornerRadius = 24.dp,
                active = inUnlockRange,
                accentColor = if (inUnlockRange) SignalEmerald else AzurePrimary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BluetoothConnected,
                                contentDescription = null,
                                tint = AzurePrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "蓝牙近场钥匙",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (hasBoundDevice) {
                            Text(
                                text = vehicle.boundBleDeviceName.ifBlank { "已绑定" },
                                style = MaterialTheme.typography.labelSmall,
                                color = AzurePrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    BleLightRadar(
                        scanning = bleState.scanning,
                        inRange = inUnlockRange,
                        rssiDbm = bleState.boundDeviceRssi,
                        hasBoundDevice = hasBoundDevice
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = when {
                            !bleState.permissionGranted -> "授予蓝牙权限后启用近场感应"
                            !bleState.bluetoothEnabled -> "请开启系统蓝牙"
                            !hasBoundDevice -> "扫描并绑定 UNI-K iDD 蓝牙模块"
                            inUnlockRange -> "近场已感应 (${bleState.boundDeviceRssi ?: "--"} dBm)"
                            bleState.scanning -> "监听车辆蓝牙信标中…"
                            else -> "已就绪 · 阈值 ${vehicle.bleUnlockRssiThreshold} dBm"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary
                    )

                    Spacer(Modifier.height(12.dp))

                    if (!bleState.permissionGranted) {
                        Button(
                            onClick = { permissionLauncher.launch(requiredPermissions) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AzurePrimary,
                                contentColor = Color.White
                            ),
                            elevation = ButtonDefaults.buttonElevation(
                                defaultElevation = 2.dp,
                                pressedElevation = 0.dp
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ble_request_permission_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BluetoothSearching,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.ble_permission_request),
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = onToggleScan,
                                enabled = bleState.bluetoothEnabled,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (bleState.scanning) AmberFuel else AzurePrimary,
                                    contentColor = Color.White,
                                    disabledContainerColor = AzurePrimary.copy(alpha = 0.45f),
                                    disabledContentColor = Color.White
                                ),
                                elevation = ButtonDefaults.buttonElevation(
                                    defaultElevation = 2.dp,
                                    pressedElevation = 0.dp
                                ),
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ble_toggle_scan_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BluetoothSearching,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (bleState.scanning) {
                                        stringResource(R.string.ble_scan_stop)
                                    } else {
                                        stringResource(R.string.ble_scan_start)
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (hasBoundDevice) {
                                Button(
                                    onClick = onUnbindDevice,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CrimsonContainer,
                                        contentColor = CrimsonAlert
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(
                                        defaultElevation = 0.dp,
                                        pressedElevation = 0.dp
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("ble_unbind_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LinkOff,
                                        contentDescription = "解绑",
                                        tint = CrimsonAlert,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "解绑",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CrimsonAlert,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Discovered BLE Devices List
            if (bleState.permissionGranted && bleState.discoveredDevices.isNotEmpty()) {
                LiquidGlassCard(
                    cornerRadius = 22.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "附近蓝牙设备 (${bleState.discoveredDevices.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        bleState.discoveredDevices.take(5).forEach { device ->
                            val isBound = device.address.equals(vehicle.boundBleDeviceAddress, ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isBound) AzurePrimary.copy(alpha = 0.12f)
                                        else Color(0x080F172A)
                                    )
                                    .liquidBounceClickable(
                                        shape = RoundedCornerShape(14.dp),
                                        onClick = { onBindDevice(device) }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = device.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${device.address} · ${device.rssiDbm} dBm",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkSecondary
                                    )
                                }
                                Text(
                                    text = if (isBound) "已绑定" else "绑定",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isBound) SignalEmerald else AzurePrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Proximity Preferences Card
            LiquidGlassCard(
                cornerRadius = 22.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "近场感应策略",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                        fontWeight = FontWeight.SemiBold
                    )

                    GlassToggleRow(
                        title = "靠近自动解锁",
                        subtitle = "进入感应区自动弹出门把手",
                        checked = vehicle.bleAutoUnlockEnabled,
                        testTag = "switch_ble_auto_unlock",
                        onCheckedChange = onSetAutoUnlock
                    )
                    GlassToggleRow(
                        title = "离车自动落锁",
                        subtitle = "远离后自动落锁并收折后视镜",
                        checked = vehicle.bleAutoLockEnabled,
                        testTag = "switch_ble_auto_lock",
                        onCheckedChange = onSetAutoLock
                    )
                    GlassToggleRow(
                        title = "迎宾灯语联动",
                        subtitle = "解锁时点亮日行灯与贯穿尾灯",
                        checked = vehicle.bleWelcomeLightEnabled,
                        testTag = "switch_ble_welcome_light",
                        onCheckedChange = onSetWelcomeLight
                    )

                    val activeTier = UnlockSensitivityTier.fromRssi(vehicle.bleUnlockRssiThreshold.toInt())
                    SensitivitySegmentedPicker(
                        selectedTier = activeTier,
                        currentRssiDbm = vehicle.bleUnlockRssiThreshold.toInt(),
                        onSelectTier = { tier -> onSetRssiThreshold(tier.rssiDbm) }
                    )
                }
            }

            // Recent Activity Logs
            if (unlockLogs.isNotEmpty()) {
                LiquidGlassCard(
                    cornerRadius = 22.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = AzurePrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "近期控车记录",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                        unlockLogs.take(6).forEach { log ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x080F172A))
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = log.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = fmt.format(Date(log.createdAtMs)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(
                Modifier
                    .navigationBarsPadding()
                    .height(120.dp)
            )
        }
    }
}

@Composable
private fun CompactWidgetStudioCard(
    vehicle: VehicleState,
    findCarFlashActive: Boolean,
    widgetPinnedOnDesktop: Boolean,
    onToggleLock: () -> Unit,
    onToggleClimate: () -> Unit,
    onToggleTrunk: () -> Unit,
    onTriggerFindCar: () -> Unit,
    onPinWidget: () -> Unit
) {
    LiquidGlassCard(
        cornerRadius = 24.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Widgets,
                        contentDescription = null,
                        tint = AzurePrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "桌面快捷控车小组件",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (widgetPinnedOnDesktop) SignalEmerald.copy(alpha = 0.14f)
                            else AzurePrimary.copy(alpha = 0.12f)
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (widgetPinnedOnDesktop) "已添加至桌面" else "4×2 精致款",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (widgetPinnedOnDesktop) SignalEmerald else AzurePrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Clean Light Glass Widget Preview (Interactive, bound to live vehicle state!)
            val widgetShape = RoundedCornerShape(18.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(widgetShape)
                    .background(Color(0xE6F5FAFF))
                    .border(
                        width = 1.dp,
                        color = GlassBorderSolid,
                        shape = widgetShape
                    )
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    // Row 1: Model + Editable Plate + Lock Badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "长安 UNI-K iDD",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "· ${vehicle.plateNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (vehicle.locked) AzurePrimary.copy(alpha = 0.14f)
                                    else SignalEmerald.copy(alpha = 0.16f)
                                )
                                .padding(horizontal = 9.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (vehicle.locked) "已落锁" else "已解锁",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (vehicle.locked) AzurePrimary else SignalEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Row 2: Exact 16:9 Full-Body Car Photo + Frosted Live Telemetry Card
                    val paint = OfficialCarPaint.fromId(vehicle.paintColorId)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Full-bleed 16:9 light-studio vehicle photo with subtle light-grey hairline border
                        Box(
                            modifier = Modifier
                                .size(width = 148.dp, height = 83.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFFD5E5FA))
                                .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(14.dp))
                        ) {
                            Image(
                                painter = painterResource(id = paint.heroDrawableRes),
                                contentDescription = "${paint.labelZh} UNI-K iDD 完整车身缩略图",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                Color(0x18D2E4F8)
                                            )
                                        )
                                    )
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(83.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xB8FFFFFF), Color(0x88E6F4FE))
                                    )
                                )
                                .border(1.dp, Color(0xCCFFFFFF), RoundedCornerShape(14.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "综合续航",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${vehicle.totalRangeKm}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = InkPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "km",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "纯电 ${vehicle.evRangeKm}km",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${vehicle.evBatteryPercent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AzurePrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(AzurePrimary.copy(alpha = 0.16f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(
                                            fraction = (vehicle.evBatteryPercent.coerceIn(0, 100) / 100f)
                                        )
                                        .height(5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(AzureBright, AzurePrimary)
                                            )
                                        )
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactWidgetPreviewBtn(
                            icon = if (vehicle.locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            label = if (vehicle.locked) "已落锁" else "落锁",
                            active = vehicle.locked,
                            testTag = "widget_preview_lock",
                            modifier = Modifier.weight(1f),
                            onClick = onToggleLock
                        )
                        CompactWidgetPreviewBtn(
                            icon = Icons.Filled.AcUnit,
                            label = if (vehicle.climateOn) "${vehicle.targetTempC}°C" else "空调",
                            active = vehicle.climateOn,
                            testTag = "widget_preview_climate",
                            modifier = Modifier.weight(1f),
                            onClick = onToggleClimate
                        )
                        CompactWidgetPreviewBtn(
                            painter = painterResource(id = R.drawable.ic_widget_trunk),
                            label = if (vehicle.trunkOpen) "关尾门" else "尾门",
                            active = vehicle.trunkOpen,
                            testTag = "widget_preview_trunk",
                            modifier = Modifier.weight(1f),
                            onClick = onToggleTrunk
                        )
                        CompactWidgetPreviewBtn(
                            icon = Icons.Filled.FlashlightOn,
                            label = "寻车",
                            active = findCarFlashActive,
                            testTag = "widget_preview_find",
                            modifier = Modifier.weight(1f),
                            onClick = onTriggerFindCar
                        )
                    }
                }
            }

            // Simplified single-line light hint strip / 48dp pill CTA
            if (!widgetPinnedOnDesktop) {
                Button(
                    onClick = onPinWidget,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AzurePrimary,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 2.dp,
                        pressedElevation = 0.dp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ble_screen_pin_widget_button")
                ) {
                    Text(
                        text = "一键添加至手机桌面",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "小组件已添加到桌面，点击上方按钮可测试",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "重新添加",
                        style = MaterialTheme.typography.labelMedium,
                        color = AzurePrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .liquidBounceClickable(
                                shape = RoundedCornerShape(8.dp),
                                onClick = onPinWidget
                            )
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("ble_screen_pin_widget_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactWidgetPreviewBtn(
    icon: ImageVector? = null,
    painter: Painter? = null,
    label: String,
    active: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val inactiveSlate = Color(0xFF1E293B)
    val contentTint = if (active) AzurePrimary else inactiveSlate
    val bgFill = if (active) AzureContainer else Color.White
    val borderColor = if (active) AzurePrimary.copy(alpha = 0.24f) else Color(0x1A0F172A)

    Column(
        modifier = modifier
            .height(46.dp)
            .liquidBounceClickable(
                shape = RoundedCornerShape(13.dp),
                onClick = onClick
            )
            .background(bgFill)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(13.dp)
            )
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (painter != null) {
            Icon(
                painter = painter,
                contentDescription = label,
                tint = contentTint,
                modifier = Modifier.size(17.dp)
            )
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentTint,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentTint,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun SensitivitySegmentedPicker(
    selectedTier: UnlockSensitivityTier,
    currentRssiDbm: Int,
    onSelectTier: (UnlockSensitivityTier) -> Unit
) {
    val tiers = UnlockSensitivityTier.entries
    val selectedIndex = tiers.indexOf(selectedTier).coerceAtLeast(0)
    val context = LocalContext.current
    val view = LocalView.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "解锁灵敏度",
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "$currentRssiDbm dBm",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = InkMuted
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x140F172A))
                .border(0.8.dp, GlassBorderSolid, RoundedCornerShape(14.dp))
                .padding(3.dp)
        ) {
            val segmentWidth = maxWidth / tiers.size
            val indicatorOffset by animateDpAsState(
                targetValue = segmentWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "sensitivity_segment_slide"
            )

            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color(0xFAFFFFFF))
                    .border(
                        width = 1.dp,
                        color = GlassBorderSolid,
                        shape = RoundedCornerShape(11.dp)
                    )
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tiers.forEach { tier ->
                    val selected = tier == selectedTier
                    val interactionSource = remember { MutableInteractionSource() }
                    val pressed by interactionSource.collectIsPressedAsState()
                    val textColor by animateColorAsState(
                        targetValue = if (selected) AzurePrimary else InkSecondary,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "sensitivity_label_color"
                    )
                    val pressScale by animateFloatAsState(
                        targetValue = if (pressed) 0.93f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "sensitivity_press_scale"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(11.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(
                                    bounded = true,
                                    color = AzureBright.copy(alpha = 0.24f)
                                ),
                                onClick = {
                                    performTactileFeedback(
                                        context = context,
                                        view = view,
                                        strong = !selected
                                    )
                                    onSelectTier(tier)
                                }
                            )
                            .graphicsLayer {
                                scaleX = pressScale
                                scaleY = pressScale
                            }
                            .testTag("ble_sensitivity_${tier.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tier.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                            color = textColor,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BleLightRadar(
    scanning: Boolean,
    inRange: Boolean,
    rssiDbm: Int?,
    hasBoundDevice: Boolean
) {
    val ringColor = if (inRange) SignalEmerald else AzurePrimary

    Box(
        modifier = Modifier.size(136.dp),
        contentAlignment = Alignment.Center
    ) {
        if (scanning) {
            // Expanding ripple rings ONLY when actively scanning
            val infiniteTransition = rememberInfiniteTransition(label = "ble_radar_pulse")
            val pulse by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2200, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "pulse_progress"
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f

                listOf(0.45f, 0.72f, 0.96f).forEach { factor ->
                    drawCircle(
                        color = ringColor.copy(alpha = 0.14f),
                        radius = maxR * factor,
                        center = center,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }

                val r1 = maxR * (0.30f + 0.68f * pulse)
                drawCircle(
                    color = ringColor.copy(alpha = (1f - pulse) * 0.45f),
                    radius = r1,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                val second = (pulse + 0.5f) % 1f
                val r2 = maxR * (0.30f + 0.68f * second)
                drawCircle(
                    color = ringColor.copy(alpha = (1f - second) * 0.30f),
                    radius = r2,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        } else {
            // Standby: crisp static low-opacity concentric circles (zero animation)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f

                listOf(0.45f, 0.72f, 0.96f).forEach { factor ->
                    drawCircle(
                        color = ringColor.copy(alpha = 0.12f),
                        radius = maxR * factor,
                        center = center,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.92f))
                .border(1.2.dp, ringColor.copy(alpha = 0.45f), CircleShape),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = when {
                    scanning -> Icons.Filled.BluetoothSearching
                    !hasBoundDevice -> Icons.Filled.BluetoothDisabled
                    inRange -> Icons.Filled.BluetoothConnected
                    else -> Icons.Filled.Bluetooth
                },
                contentDescription = null,
                tint = ringColor,
                modifier = Modifier.size(22.dp)
            )
            if (rssiDbm != null) {
                Text(
                    text = "$rssiDbm",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun GlassToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AzurePrimary,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = InkMuted.copy(alpha = 0.35f),
                uncheckedBorderColor = Color.Transparent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
