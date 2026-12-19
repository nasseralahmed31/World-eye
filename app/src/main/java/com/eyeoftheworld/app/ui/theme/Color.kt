package com.eyeoftheworld.app.ui.theme

import androidx.compose.ui.graphics.Color

val DeepVoid = Color(0xFF040812)
val AbyssNavy = Color(0xFF081120)
val GlassPanel = Color(0xD90B172A)
val GlassCard = Color(0xFF102038)
val GlassBorder = Color(0x4000E5FF)

val NeonCyan = Color(0xFF00E5FF)
val CyberEmerald = Color(0xFF00FFA3)
val SolarAmber = Color(0xFFFFB300)
val LaserCoral = Color(0xFFFF4D6D)
val ElectricViolet = Color(0xFFB388FF)
val SkyIce = Color(0xFFE0F7FA)
val MutedSlate = Color(0xFF8CA3BF)

fun categoryAccentColor(categoryKey: String): Color = when (categoryKey) {
    "person" -> CyberEmerald
    "tech" -> NeonCyan
    "food" -> SolarAmber
    "fashion" -> ElectricViolet
    "nature" -> Color(0xFF34D399)
    "vehicle" -> LaserCoral
    else -> NeonCyan
}
