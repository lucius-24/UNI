package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Unified Phase 1 Page Background 135° Gradient (#EAF3FF -> #DCE9FF -> #E8E6FF)
val MistBgTop = Color(0xFFEAF3FF)
val MistBgMid = Color(0xFFDCE9FF)
val MistBgBottom = Color(0xFFE8E6FF)
val LightSurface = Color(0xFFF5F9FF)
val SoftCardSurface = Color(0xADFFFFFF)          // rgba(255, 255, 255, 0.68)
val HairlineBorder = Color(0xD9FFFFFF)           // rgba(255, 255, 255, 0.85)

// Clean Modern Glassmorphism Surface & Border Tokens
val GlassFillBase = Color(0xADFFFFFF)            // rgba(255, 255, 255, 0.68)
val GlassBorderSolid = Color(0xD9FFFFFF)         // rgba(255, 255, 255, 0.85)
val DockFillGlass = Color(0xE0FFFFFF)            // rgba(255, 255, 255, 0.88)
val DockBottomScrimEnd = Color(0xF0E8EEFF)       // rgba(232, 238, 255, 0.94)
val DockShadowColor = Color(0x140F172A)          // rgba(15, 23, 42, 0.08)

// Legacy aliases mapped cleanly to unified glass tokens
val GlassFillTop = GlassFillBase
val GlassFillMid = GlassFillBase
val GlassFillBottom = GlassFillBase
val GlassBorderTopLeft = GlassBorderSolid
val GlassBorderMid = GlassBorderSolid
val GlassBorderBottomRight = GlassBorderSolid
val GlassActiveFillTop = Color(0xCCE6F2FF)
val GlassActiveFillBottom = Color(0xADFFFFFF)

// Unified Semantic Brand & Telemetry Palette
val AzurePrimary = Color(0xFF007AFF)             // 品牌与纯电蓝 #007AFF
val AzureBright = Color(0xFF389BFF)
val AzureOrb = Color(0xFF60A5FA)
val AzureContainer = Color(0xFFE6F2FF)           // 纯电浅底 #E6F2FF
val CobaltAccent = Color(0xFF2563EB)
val PeriwinkleOrb = Color(0xFFA5B4FC)

val SignalEmerald = Color(0xFF10B981)            // 健康绿 #10B981
val EmeraldContainer = Color(0xFFD1FAE5)
val AmberFuel = Color(0xFFF59E0B)                // 燃油与警告橙 #F59E0B
val AmberContainer = Color(0xFFFEF3C7)           // 燃油浅底 #FEF3C7
val CrimsonAlert = Color(0xFFEF4444)             // 异常红 #EF4444
val CrimsonContainer = Color(0xFFFEE2E2)

// Unified Slate Typography Hierarchy
val InkPrimary = Color(0xFF0F172A)               // 文字主色 #0F172A
val InkSecondary = Color(0xFF475569)             // 文字次色 #475569
val InkMuted = Color(0xFF94A3B8)                 // 文字弱色 #94A3B8
