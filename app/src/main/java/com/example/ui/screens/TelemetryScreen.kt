package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.OilBarrel
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DiagnosticItem
import com.example.model.DiagnosticStatus
import com.example.model.OfficialCarPaint
import com.example.model.TireStatus
import com.example.model.VehicleState
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.liquidBounceClickable
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberFuel
import com.example.ui.theme.AzureBright
import com.example.ui.theme.AzureContainer
import com.example.ui.theme.AzurePrimary
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.GlassBorderSolid
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SignalEmerald
import java.util.Locale

private val TpmsStageRadialCenter = Color(0xFFD8E9FC)
private val TpmsStageRadialEdge = Color(0xFFCDE1F8)

@Composable
fun TelemetryScreen(
    vehicle: VehicleState,
    tires: List<TireStatus>,
    diagnosticItems: List<DiagnosticItem>,
    diagnosticScanning: Boolean,
    diagnosticProgress: Float,
    onRunDiagnosticScan: () -> Unit
) {
    val scrollState = rememberScrollState()
    var showVehicleDetailsDialog by remember { mutableStateOf(false) }

    if (showVehicleDetailsDialog) {
        VehicleDetailsDialog(
            vehicle = vehicle,
            onDismiss = { showVehicleDetailsDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Minimalist Header (no duplicate sync/refresh/connection area)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "实时数据",
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "里程 ${vehicle.odometerKm} km · 综合 ${vehicle.totalRangeKm} km",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary
                    )
                }

                LiquidGlassPill(
                    active = true,
                    accentColor = SignalEmerald
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HealthAndSafety,
                            contentDescription = "健康评分",
                            tint = SignalEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${vehicle.healthScore} 分",
                            style = MaterialTheme.typography.labelLarge,
                            color = SignalEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Dual Animated Ring Gauges Card
            DualRingTelemetryCard(vehicle = vehicle)

            // Strictly Aligned 3-Metric Vitals Strip (uniform height + 2-line layout + single-source 12V)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniVitalGlassTile(
                    icon = Icons.Filled.BatteryChargingFull,
                    label = "电池健康",
                    value = "${vehicle.batteryHealthPercent}%",
                    tint = SignalEmerald,
                    modifier = Modifier.weight(1f)
                )
                MiniVitalGlassTile(
                    icon = Icons.Filled.OilBarrel,
                    label = "机油寿命",
                    value = "${vehicle.oilLifePercent}%",
                    tint = AmberFuel,
                    modifier = Modifier.weight(1f)
                )
                MiniVitalGlassTile(
                    icon = Icons.Filled.Speed,
                    label = "12V 蓄电",
                    value = "${String.format(Locale.US, "%.1f", vehicle.battery12vVolts)} V",
                    tint = AzurePrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Four-Wheel TPMS & Body Sensors Card
            LiquidGlassCard(
                cornerRadius = 24.dp,
                active = diagnosticScanning,
                accentColor = AzurePrimary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "车身与胎压",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "标准 2.3–2.8 bar",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusGlassChip(
                            label = if (vehicle.locked) "四门锁闭" else "车门未锁",
                            ok = vehicle.locked,
                            modifier = Modifier.weight(1f)
                        )
                        StatusGlassChip(
                            label = if (vehicle.sunroofClosed) "天窗闭合" else "天窗开启",
                            ok = vehicle.sunroofClosed,
                            modifier = Modifier.weight(1f)
                        )
                        StatusGlassChip(
                            label = if (!vehicle.trunkOpen) "尾门闭合" else "尾门开启",
                            ok = !vehicle.trunkOpen,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Airy Light Ice-Blue Studio Top-Down Stage (seamlessly blended with bright top-down car)
                    val activePaint = OfficialCarPaint.fromId(vehicle.paintColorId)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(238.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        TpmsStageRadialCenter,
                                        TpmsStageRadialEdge
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = GlassBorderSolid,
                                shape = RoundedCornerShape(18.dp)
                            )
                    ) {
                        // Subtle connector lines linking corner tire pods to wheel positions
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val topY = size.height * 0.23f
                            val botY = size.height * 0.77f
                            val leftEnd = 104.dp.toPx()
                            val rightStart = size.width - 104.dp.toPx()
                            val carHalfW = 42.dp.toPx()
                            val lineColor = AzurePrimary.copy(alpha = 0.24f)
                            if (cx - carHalfW > leftEnd) {
                                drawLine(lineColor, Offset(leftEnd, topY), Offset(cx - carHalfW, topY), strokeWidth = 1.2.dp.toPx())
                                drawLine(lineColor, Offset(leftEnd, botY), Offset(cx - carHalfW, botY), strokeWidth = 1.2.dp.toPx())
                            }
                            if (rightStart > cx + carHalfW) {
                                drawLine(lineColor, Offset(cx + carHalfW, topY), Offset(rightStart, topY), strokeWidth = 1.2.dp.toPx())
                                drawLine(lineColor, Offset(cx + carHalfW, botY), Offset(rightStart, botY), strokeWidth = 1.2.dp.toPx())
                            }
                        }

                        // Frameless Bright-Studio Top-Down Vehicle Render (edge-feathered seamlessly into light stage)
                        Image(
                            painter = painterResource(id = activePaint.topViewDrawableRes),
                            contentDescription = "长安 UNI-K iDD ${activePaint.labelZh}俯视胎压监测图",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .width(156.dp)
                                .fillMaxHeight()
                                .align(Alignment.Center)
                                .padding(vertical = 8.dp)
                                .graphicsLayer {
                                    compositingStrategy = CompositingStrategy.Offscreen
                                }
                                .drawWithContent {
                                    drawContent()
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colorStops = arrayOf(
                                                0.0f to Color.Transparent,
                                                0.16f to Color.Black,
                                                0.84f to Color.Black,
                                                1.0f to Color.Transparent
                                            )
                                        ),
                                        blendMode = BlendMode.DstIn
                                    )
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            colorStops = arrayOf(
                                                0.0f to Color.Transparent,
                                                0.07f to Color.Black,
                                                0.93f to Color.Black,
                                                1.0f to Color.Transparent
                                            )
                                        ),
                                        blendMode = BlendMode.DstIn
                                    )
                                }
                                .rotate(activePaint.topViewRotationDeg)
                        )

                        if (diagnosticScanning) {
                            val animatedSweep by animateFloatAsState(
                                targetValue = diagnosticProgress,
                                animationSpec = tween(140, easing = LinearEasing),
                                label = "scan_sweep"
                            )
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val scanY = size.height * animatedSweep
                                drawLine(
                                    brush = Brush.horizontalGradient(
                                        listOf(Color.Transparent, AzurePrimary, Color.Transparent)
                                    ),
                                    start = Offset(0f, scanY),
                                    end = Offset(size.width, scanY),
                                    strokeWidth = 2.dp.toPx()
                                )
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            AzurePrimary.copy(alpha = 0.18f)
                                        ),
                                        startY = (scanY - 48f).coerceAtLeast(0f),
                                        endY = scanY
                                    ),
                                    topLeft = Offset(0f, (scanY - 48f).coerceAtLeast(0f)),
                                    size = Size(size.width, 48f)
                                )
                            }
                        }

                        if (tires.size >= 4) {
                            TireOverlayPod(
                                tire = tires[0],
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                            )
                            TireOverlayPod(
                                tire = tires[1],
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                            )
                            TireOverlayPod(
                                tire = tires[2],
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                            )
                            TireOverlayPod(
                                tire = tires[3],
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                            )
                        }
                    }
                }
            }

            // Complete "查看车辆明细" 56dp Entry Card
            LiquidGlassCard(
                cornerRadius = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .liquidBounceClickable(
                        shape = RoundedCornerShape(16.dp),
                        onClick = { showVehicleDetailsDialog = true }
                    )
                    .testTag("vehicle_details_card")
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
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(AzureContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                            contentDescription = "查看车辆明细",
                            tint = AzurePrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "查看车辆明细",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            text = "VIN 码、配置与保养记录",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "进入车辆明细",
                        tint = InkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Clean 48dp Full-Pill Primary Health Check Button (Shield/Health icon, no 3D stroke)
            Button(
                onClick = onRunDiagnosticScan,
                enabled = !diagnosticScanning,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AzurePrimary,
                    contentColor = Color.White,
                    disabledContainerColor = AzurePrimary.copy(alpha = 0.65f),
                    disabledContentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 2.dp,
                    pressedElevation = 0.dp
                ),
                contentPadding = PaddingValues(horizontal = 20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("run_diagnostic_scan_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.HealthAndSafety,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (diagnosticScanning) {
                        "全车体检中 ${(diagnosticProgress * 100).toInt()}%"
                    } else {
                        stringResource(R.string.action_diagnostic_scan)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (diagnosticScanning) {
                LinearProgressIndicator(
                    progress = { diagnosticProgress },
                    color = AzurePrimary,
                    trackColor = AzurePrimary.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                )
            }

            // Minimalist 6-System Diagnostic Report (linked to live TPMS >2.8 bar & single-source 12V)
            LiquidGlassCard(
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "系统体检报告",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                        fontWeight = FontWeight.SemiBold
                    )

                    diagnosticItems.forEach { item ->
                        val statusColor = when (item.status) {
                            DiagnosticStatus.NORMAL -> SignalEmerald
                            DiagnosticStatus.HIGH -> AmberFuel
                            DiagnosticStatus.WARNING -> CrimsonAlert
                        }
                        val statusIcon = when (item.status) {
                            DiagnosticStatus.NORMAL -> Icons.Filled.CheckCircle
                            DiagnosticStatus.HIGH, DiagnosticStatus.WARNING -> Icons.Filled.Warning
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = item.status.labelZh,
                                tint = statusColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = item.detail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary
                                )
                            }
                            Text(
                                text = item.status.labelZh,
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColor,
                                fontWeight = FontWeight.SemiBold
                            )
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
private fun VehicleDetailsDialog(
    vehicle: VehicleState,
    onDismiss: () -> Unit
) {
    val paint = OfficialCarPaint.fromId(vehicle.paintColorId)
    val voltageStr = String.format(Locale.US, "%.1f V", vehicle.battery12vVolts)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xF5F4F9FF),
        titleContentColor = InkPrimary,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "车辆明细与保养档案",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailKeyValueRow("车型版本", vehicle.modelName)
                DetailKeyValueRow("车牌号码", vehicle.plateNumber)
                DetailKeyValueRow("车辆识别代号 (VIN)", vehicle.vinCode)
                DetailKeyValueRow("官方车漆", "${paint.labelZh} · ${paint.finishLabelZh}")
                DetailKeyValueRow("动力系统", "蓝鲸 NE1.5T · 30.74kWh iDD")
                DetailKeyValueRow("当前总里程", "${vehicle.odometerKm} km")
                DetailKeyValueRow("12V 蓄电池", voltageStr)
                DetailKeyValueRow("下次建议保养", "30,000 km 或 6 个月后")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("知道了", color = AzurePrimary, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun DetailKeyValueRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xB8FFFFFF))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = InkPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DualRingTelemetryCard(vehicle: VehicleState) {
    LiquidGlassCard(
        cornerRadius = 24.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TelemetryRingGauge(
                title = "纯电电量",
                percent = vehicle.evBatteryPercent.toInt(),
                subValue = "${vehicle.evRangeKm} km · 30.7kWh",
                startColor = AzurePrimary,
                endColor = AzureBright,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            TelemetryRingGauge(
                title = "燃油余量",
                percent = vehicle.fuelPercent.toInt(),
                subValue = "${vehicle.fuelRangeKm} km · 1.5T",
                startColor = AmberFuel,
                endColor = Color(0xFFF59E0B),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TelemetryRingGauge(
    title: String,
    percent: Int,
    subValue: String,
    startColor: Color,
    endColor: Color,
    modifier: Modifier = Modifier
) {
    val sweep by animateFloatAsState(
        targetValue = (percent.coerceIn(0, 100) / 100f) * 260f,
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "ring_sweep"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(112.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 9.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

                drawArc(
                    color = Color(0x140F172A),
                    startAngle = 140f,
                    sweepAngle = 260f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                drawArc(
                    brush = Brush.sweepGradient(listOf(startColor, endColor, startColor)),
                    startAngle = 140f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = InkPrimary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary
                )
            }
        }

        Spacer(Modifier.height(2.dp))
        Text(
            text = subValue,
            style = MaterialTheme.typography.labelSmall,
            color = startColor,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun MiniVitalGlassTile(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        cornerRadius = 16.dp,
        modifier = modifier.height(76.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start
        ) {
            // Line 1: Icon + Metric Value (strict single-line alignment across all 3 cards)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = InkPrimary,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(Modifier.height(4.dp))
            // Line 2: Metric Label
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = InkSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun StatusGlassChip(
    label: String,
    ok: Boolean,
    modifier: Modifier = Modifier
) {
    LiquidGlassPill(
        active = !ok,
        accentColor = if (ok) AzurePrimary else AmberFuel,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (ok) SignalEmerald else AmberFuel)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = InkPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun TireOverlayPod(
    tire: TireStatus,
    modifier: Modifier = Modifier
) {
    val pressureColor = when {
        tire.isLow -> CrimsonAlert
        tire.isHigh -> AmberFuel
        else -> AzurePrimary
    }
    val podFill = when {
        tire.isLow -> Color(0xF0FEF2F2)
        tire.isHigh -> AmberContainer.copy(alpha = 0.90f)
        else -> Color(0xEBFFFFFF)
    }
    val podBorder = when {
        tire.isLow -> CrimsonAlert.copy(alpha = 0.40f)
        tire.isHigh -> AmberFuel.copy(alpha = 0.45f)
        else -> GlassBorderSolid
    }

    Box(
        modifier = modifier
            .widthIn(min = 92.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(podFill)
            .border(
                width = 1.dp,
                color = podBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Line 1: Position + Temperature (12sp, strict nowrap)
            Text(
                text = "${tire.positionLabel} · ${tire.tempC}℃",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = InkSecondary,
                maxLines = 1,
                softWrap = false
            )
            // Line 2: Pressure in bar (16sp Bold, strict nowrap, >2.8 bar highlighted amber #F59E0B)
            Text(
                text = String.format(Locale.US, "%.1f bar", tire.pressureBar),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = pressureColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
