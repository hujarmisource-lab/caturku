package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Light Palette - Warm Ivory & Emerald Studio
val LightBackground = Color(0xFFF6F4EE)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEBE7DC)
val LightSurfaceContainer = Color(0xFFF0EDE4)
val LightOnBackground = Color(0xFF161B20)
val LightOnSurface = Color(0xFF161B20)
val LightOnSurfaceVariant = Color(0xFF5A636E)
val LightPrimary = Color(0xFF1C5D46)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFCDEEE0)
val LightOnPrimaryContainer = Color(0xFF072B1E)
val LightSecondary = Color(0xFF3E5263)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFDCE6EE)
val LightOnSecondaryContainer = Color(0xFF13222F)
val LightTertiary = Color(0xFFB58124)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFF9E8C4)
val LightOnTertiaryContainer = Color(0xFF382400)
val LightOutline = Color(0xFFD2CEC2)
val LightError = Color(0xFFBA2D2D)

// Dark Palette - Obsidian Slate & Sage Emerald
val DarkBackground = Color(0xFF11151A)
val DarkSurface = Color(0xFF191F26)
val DarkSurfaceVariant = Color(0xFF252D37)
val DarkSurfaceContainer = Color(0xFF1E252D)
val DarkOnBackground = Color(0xFFEFF2F5)
val DarkOnSurface = Color(0xFFEFF2F5)
val DarkOnSurfaceVariant = Color(0xFFA0AAB6)
val DarkPrimary = Color(0xFF56C999)
val DarkOnPrimary = Color(0xFF06291B)
val DarkPrimaryContainer = Color(0xFF134533)
val DarkOnPrimaryContainer = Color(0xFFC6F3DF)
val DarkSecondary = Color(0xFF9FB8CD)
val DarkOnSecondary = Color(0xFF102230)
val DarkSecondaryContainer = Color(0xFF273949)
val DarkOnSecondaryContainer = Color(0xFFD4E5F4)
val DarkTertiary = Color(0xFFE3B65B)
val DarkOnTertiary = Color(0xFF312100)
val DarkTertiaryContainer = Color(0xFF4F380B)
val DarkOnTertiaryContainer = Color(0xFFFCE6B8)
val DarkOutline = Color(0xFF323C47)
val DarkError = Color(0xFFE66A6A)

// Board Themes
enum class BoardTheme(
  val label: String,
  val lightSquare: Color,
  val darkSquare: Color,
  val coordOnLight: Color,
  val coordOnDark: Color,
  val lastMoveLight: Color,
  val lastMoveDark: Color,
  val selectedSquare: Color,
  val hintHighlight: Color,
  val checkGlow: Color,
) {
  EMERALD(
    label = "Zamrud",
    lightSquare = Color(0xFFEEEED2),
    darkSquare = Color(0xFF527D5A),
    coordOnLight = Color(0xFF476E4E),
    coordOnDark = Color(0xFFE8EAD0),
    lastMoveLight = Color(0xFFF5EC7E),
    lastMoveDark = Color(0xFF9BB44B),
    selectedSquare = Color(0xFFF4D058),
    hintHighlight = Color(0xFF26A69A),
    checkGlow = Color(0xFFD93838),
  ),
  WALNUT(
    label = "Walnut",
    lightSquare = Color(0xFFF0D9B5),
    darkSquare = Color(0xFFB58863),
    coordOnLight = Color(0xFF8C6240),
    coordOnDark = Color(0xFFF2DFC1),
    lastMoveLight = Color(0xFFF7EC74),
    lastMoveDark = Color(0xFFD1B353),
    selectedSquare = Color(0xFFEEC54B),
    hintHighlight = Color(0xFF2A9D8F),
    checkGlow = Color(0xFFD93838),
  ),
  SLATE(
    label = "Batu Tulis",
    lightSquare = Color(0xFFE2E6EC),
    darkSquare = Color(0xFF67788B),
    coordOnLight = Color(0xFF536374),
    coordOnDark = Color(0xFFE5EAF0),
    lastMoveLight = Color(0xFFBCD4F2),
    lastMoveDark = Color(0xFF6B93BA),
    selectedSquare = Color(0xFFE8C458),
    hintHighlight = Color(0xFF1F9D8B),
    checkGlow = Color(0xFFD93838),
  ),
}
