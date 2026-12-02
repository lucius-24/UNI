package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AzureBright
import com.example.ui.theme.AzurePrimary
import com.example.ui.theme.DockShadowColor
import com.example.ui.theme.GlassBorderSolid
import com.example.ui.theme.GlassFillBase
import com.example.ui.theme.MistBgBottom
import com.example.ui.theme.MistBgMid
import com.example.ui.theme.MistBgTop

/**
 * Unified 135° clean atmospheric sky-periwinkle backdrop:
 * #EAF3FF -> #DCE9FF -> #E8E6FF with subtle airiness for frosted glass cards.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Exact 135° diagonal gradient: top-left (#EAF3FF) -> center (#DCE9FF) -> bottom-right (#E8E6FF)
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(MistBgTop, MistBgMid, MistBgBottom),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
            )
            // Subtle upper-right soft pearl luminance for depth
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x40FFFFFF), Color.Transparent),
                    center = Offset(size.width * 0.78f, size.height * 0.14f),
                    radius = size.width * 0.65f
                ),
                center = Offset(size.width * 0.78f, size.height * 0.14f),
                radius = size.width * 0.65f
            )
        }
        content()
    }
}

/**
 * Clean Modern Glassmorphism Card (Phase 1 Spec):
 * - background: rgba(255, 255, 255, 0.68)
 * - border: 1.dp solid rgba(255, 255, 255, 0.85)
 * - cornerRadius: 24.dp outer cards / 16.dp inner secondary cards
 * - zero heavy inner bevel glow or dated 3D multi-stop strokes
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    active: Boolean = false,
    accentColor: Color = AzurePrimary,
    content: @Composable BoxScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val fillColor by animateColorAsState(
        targetValue = if (active) {
            Color(
                red = (0.88f + accentColor.red * 0.12f).coerceIn(0f, 1f),
                green = (0.91f + accentColor.green * 0.09f).coerceIn(0f, 1f),
                blue = (0.94f + accentColor.blue * 0.06f).coerceIn(0f, 1f),
                alpha = 0.84f
            )
        } else {
            GlassFillBase
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glass_card_fill"
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) accentColor.copy(alpha = 0.42f) else GlassBorderSolid,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glass_card_border"
    )

    Box(
        modifier = modifier
            .shadow(
                elevation = if (active) 10.dp else 6.dp,
                shape = shape,
                ambientColor = DockShadowColor,
                spotColor = Color(0x160F172A)
            )
            .clip(shape)
            .background(fillColor)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = shape
            ),
        content = content
    )
}

/**
 * Clean translucent glass pill chip / badge.
 */
@Composable
fun LiquidGlassPill(
    modifier: Modifier = Modifier,
    active: Boolean = false,
    accentColor: Color = AzurePrimary,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(50)
    val fillColor = if (active) accentColor.copy(alpha = 0.14f) else Color(0xB8FFFFFF)
    val borderColor = if (active) accentColor.copy(alpha = 0.42f) else GlassBorderSolid

    val interactiveModifier = if (onClick != null) {
        modifier.liquidBounceClickable(shape = shape, onClick = onClick)
    } else {
        modifier.clip(shape)
    }

    Box(
        modifier = interactiveModifier
            .background(fillColor)
            .border(width = 1.dp, color = borderColor, shape = shape),
        content = content
    )
}

/**
 * Crisp linear-motor tactile feedback helper that respects system haptic preferences
 * and delivers reliable, sharp feedback across Android OEM devices.
 */
fun performTactileFeedback(
    context: Context,
    view: View,
    strong: Boolean = false
) {
    val systemEnabled = runCatching {
        Settings.System.getInt(
            context.contentResolver,
            Settings.System.HAPTIC_FEEDBACK_ENABLED,
            1
        ) != 0
    }.getOrDefault(true)
    if (!systemEnabled) return

    val vibrated = runCatching {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator != null && vibrator.hasVibrator()) {
            val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect.createPredefined(
                    if (strong) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK
                )
            } else {
                VibrationEffect.createOneShot(if (strong) 14L else 8L, if (strong) 130 else 85)
            }
            vibrator.vibrate(effect)
            true
        } else {
            false
        }
    }.getOrDefault(false)

    if (!vibrated) {
        val constant = if (strong) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.CONTEXT_CLICK
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.SEGMENT_TICK
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
        }
        view.performHapticFeedback(constant, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
    }
}

/**
 * Silky fluid spring press-scale + crisp tactile haptic feedback + luminous Azure ripple.
 */
fun Modifier.liquidBounceClickable(
    shape: Shape = RoundedCornerShape(16.dp),
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val context = LocalContext.current
    val view = LocalView.current
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "liquid_press_scale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(color = AzureBright.copy(alpha = 0.24f)),
            enabled = enabled,
            onClick = {
                performTactileFeedback(context = context, view = view, strong = true)
                onClick()
            }
        )
}
