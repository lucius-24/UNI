package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.OfficialCarPaint
import com.example.ui.theme.AzurePrimary
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary

@Composable
fun OfficialPaintPickerDialog(
    currentPaint: OfficialCarPaint,
    onDismiss: () -> Unit,
    onConfirm: (OfficialCarPaint) -> Unit
) {
    var previewPaint by remember(currentPaint) { mutableStateOf(currentPaint) }
    val context = LocalContext.current
    val view = LocalView.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xF5F4F9FF),
        titleContentColor = InkPrimary,
        shape = RoundedCornerShape(26.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Palette,
                    contentDescription = null,
                    tint = AzurePrimary,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "官方车漆自定义",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary
                    )
                    Text(
                        text = "2022款 长安 UNI-K iDD 原厂车漆",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Live 16:9 Studio Car Paint Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .shadow(
                            elevation = 8.dp,
                            shape = RoundedCornerShape(18.dp),
                            ambientColor = AzurePrimary.copy(alpha = 0.20f)
                        )
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Color(0xB8FFFFFF), RoundedCornerShape(18.dp))
                ) {
                    Crossfade(
                        targetState = previewPaint,
                        animationSpec = tween(durationMillis = 320),
                        label = "paint_dialog_preview"
                    ) { paint ->
                        Image(
                            painter = painterResource(id = paint.heroDrawableRes),
                            contentDescription = "UNI-K iDD ${paint.labelZh}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Transparent, Color(0xB80B1524))
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MetallicPaintOrb(
                            paint = previewPaint,
                            sizeDp = 12f
                        )
                        Text(
                            text = "${previewPaint.labelZh} · ${previewPaint.finishLabelZh}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // 3x2 Official Paint Swatch Grid
                val rows = remember { OfficialCarPaint.entries.chunked(3) }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { rowPaints ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowPaints.forEach { paint ->
                                val selected = paint == previewPaint
                                val scale by animateFloatAsState(
                                    targetValue = if (selected) 1.03f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "paint_swatch_scale"
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                        }
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (selected) AzurePrimary.copy(alpha = 0.14f)
                                            else Color(0xB8FFFFFF)
                                        )
                                        .border(
                                            width = if (selected) 1.4.dp else 0.9.dp,
                                            color = if (selected) AzurePrimary else Color(0xCCFFFFFF),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .liquidBounceClickable(
                                            shape = RoundedCornerShape(16.dp),
                                            onClick = {
                                                performTactileFeedback(
                                                    context = context,
                                                    view = view,
                                                    strong = true
                                                )
                                                previewPaint = paint
                                            }
                                        )
                                        .padding(vertical = 10.dp, horizontal = 6.dp)
                                        .testTag("paint_option_${paint.id}"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        MetallicPaintOrb(
                                            paint = paint,
                                            sizeDp = 30f,
                                            selected = selected
                                        )
                                        if (selected) {
                                            val checkTint = if (paint == OfficialCarPaint.STAR_WHITE) {
                                                AzurePrimary
                                            } else {
                                                Color.White
                                            }
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "已选中",
                                                tint = checkTint,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = paint.labelZh,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) AzurePrimary else InkPrimary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = InkSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(previewPaint) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AzurePrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("save_paint_button")
            ) {
                Text("应用车漆", fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun MetallicPaintOrb(
    paint: OfficialCarPaint,
    sizeDp: Float,
    selected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val primary = Color(paint.swatchPrimaryHex)
    val highlight = Color(paint.swatchHighlightHex)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .shadow(
                elevation = if (selected) 6.dp else 2.dp,
                shape = CircleShape,
                ambientColor = primary.copy(alpha = 0.45f)
            )
            .clip(CircleShape)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(highlight, primary, primary.copy(alpha = 0.92f)),
                    center = Offset(sizeDp * 0.85f, sizeDp * 0.75f)
                )
            )
            .border(
                width = if (selected) 1.8.dp else 1.dp,
                color = if (selected) Color.White else Color(0x99FFFFFF),
                shape = CircleShape
            )
    )
}
