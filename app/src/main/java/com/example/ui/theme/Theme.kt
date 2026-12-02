package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

enum class AppVisualTheme(val id: String, val title: String, val description: String) {
    M3_SLIM("m3_slim", "Material Design 3 Slim", "Material 3 refinado com bordas finas, superfícies leves e grade compacta"),
    M3_OLED("m3_oled", "Material Design 3 OLED", "Material 3 em preto absoluto (#000000) com alto contraste tonal e economia OLED"),
    M3_MATTE("m3_matte", "Material Design 3 Fosco", "Material 3 com acabamento fosco acetinado (matte), contraste suave e zero brilho"),
    IOS26_GLASS("ios26", "iOS 26 Liquid Glass (Ultra Spatial)", "Vidro líquido espacial, desfoque dinâmico acrílico, cantos super-elípticos e ícones animados com física fluida"),
    IOS6_SKEUOMORPHIC("ios6", "iOS 6 Skeuomorphic (2012)", "Textura de linho, barras de cabeçalho brilhantes com bevel metálico, gloss e botões táteis"),
    AERO_GLASS("aeroglass", "Windows Aero Glass (Frosted Blur)", "Efeito de vidro translúcido com desfoque de fundo (backdrop-filter), chanfros especulares e reflexo gloss"),
    WHITE_STUDIO("white", "Branco (Clean Studio Light)", "Interface clara, moderna, de alto contraste em tons de branco e alumínio puro"),
    DARK_OLED("dark", "Dark (OLED Pro Studio)", "Fundo preto absoluto, acentos neon ciano/verde e contraste dinâmico de estúdio"),
    PIXEL_16BIT("pixel16", "16-Bit Pixel Art (Retro Synth/Arcade)", "Design retrô pixel art 16-bits autêntico com traços geométricos em blocos, bordas chanfradas 3D, fontes monospace e paleta arcade"),
    PIXEL_16BIT_LITE("pixel16_lite", "16-Bit Lite (Eco GPU / Ultra Leve)", "Tema 16-bits plano sem texturas, sombras ou blur para máxima fluidez e economia de placa gráfica")
}

private val M3SlimColorScheme =
  darkColorScheme(
    primary = Color(0xFF38BDF8),
    secondary = Color(0xFF818CF8),
    tertiary = Color(0xFF2DD4BF),
    background = Color(0xFF0D1117),
    surface = Color(0xFF141A22),
    surfaceVariant = Color(0xFF1C2430),
    outline = Color(0xFF2B3544),
    onPrimary = Color(0xFF04131D),
    onSecondary = Color.White,
    onTertiary = Color(0xFF031917),
    onBackground = Color(0xFFE6EDF3),
    onSurface = Color(0xFFDCE3EB)
  )

private val M3OledColorScheme =
  darkColorScheme(
    primary = Color(0xFF38BDF8),
    secondary = Color(0xFF22C55E),
    tertiary = Color(0xFFF59E0B),
    background = Color(0xFF000000),
    surface = Color(0xFF05070A),
    surfaceVariant = Color(0xFF0D1118),
    outline = Color(0xFF1E2634),
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onTertiary = Color.Black,
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFE2E8F0)
  )

private val M3MatteColorScheme =
  darkColorScheme(
    primary = Color(0xFFA8C7FA),
    secondary = Color(0xFF93D9B5),
    tertiary = Color(0xFFF3C68F),
    background = Color(0xFF181A1F),
    surface = Color(0xFF21242B),
    surfaceVariant = Color(0xFF2A2E37),
    outline = Color(0xFF3B404C),
    onPrimary = Color(0xFF0D1B2E),
    onSecondary = Color(0xFF0D2318),
    onTertiary = Color(0xFF2B1C08),
    onBackground = Color(0xFFE6E8EC),
    onSurface = Color(0xFFD5D8DF)
  )

private val iOS26ColorScheme =
  darkColorScheme(
    primary = iOS26NeonCyan,
    secondary = iOS26ElectricViolet,
    tertiary = iOS26LaserPink,
    background = iOS26SpatialBlack,
    surface = iOS26GlassSurface,
    onPrimary = Color.Black,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color.White,
    onSurface = Color(0xFFF8FAFC)
  )

private val AeroGlassColorScheme =
  darkColorScheme(
    primary = Color(0xFF38BDF8),
    secondary = Color(0xFF60A5FA),
    tertiary = Color(0xFF818CF8),
    background = Color(0xFF0B0F17),
    surface = Color(0xFF1E2838),
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onTertiary = Color.White,
    onBackground = Color.White,
    onSurface = Color(0xFFE2E8F0)
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = NeonCyan, 
    secondary = EmeraldGreen, 
    tertiary = Amber,
    background = Black,
    surface = DarkGray,
    onPrimary = Black,
    onSecondary = Black,
    onTertiary = Black,
    onBackground = White,
    onSurface = LightGray
  )

private val WhiteColorScheme =
  lightColorScheme(
    primary = WhiteStudioAccent,
    secondary = Color(0xFF0D9488),
    tertiary = Color(0xFFD97706),
    background = WhiteStudioBackground,
    surface = WhiteStudioCard,
    surfaceVariant = Color(0xFFEFF3F8),
    outline = WhiteStudioBorder,
    onPrimary = White,
    onSecondary = White,
    onTertiary = White,
    onBackground = WhiteStudioTextPrimary,
    onSurface = WhiteStudioTextPrimary,
    onSurfaceVariant = WhiteStudioTextSecondary
  )

private val iOS6ColorScheme =
  darkColorScheme(
    primary = iOS6BlueButtonTop,
    secondary = Color(0xFF43A047),
    tertiary = Color(0xFFFFB300),
    background = iOS6LinenBackground,
    surface = Color(0xFF333842),
    onPrimary = White,
    onSecondary = White,
    onTertiary = Black,
    onBackground = White,
    onSurface = iOS6GlossTop
  )

private val M3SlimShapes = Shapes(
  extraSmall = RoundedCornerShape(4.dp),
  small = RoundedCornerShape(6.dp),
  medium = RoundedCornerShape(8.dp),
  large = RoundedCornerShape(10.dp),
  extraLarge = RoundedCornerShape(14.dp)
)

private val M3StandardShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(12.dp),
  large = RoundedCornerShape(16.dp),
  extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun MyApplicationTheme(
  appVisualTheme: AppVisualTheme = AppVisualTheme.DARK_OLED,
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = when (appVisualTheme) {
      AppVisualTheme.M3_SLIM -> M3SlimColorScheme
      AppVisualTheme.M3_OLED -> M3OledColorScheme
      AppVisualTheme.M3_MATTE -> M3MatteColorScheme
      AppVisualTheme.IOS26_GLASS -> iOS26ColorScheme
      AppVisualTheme.IOS6_SKEUOMORPHIC -> iOS6ColorScheme
      AppVisualTheme.AERO_GLASS -> AeroGlassColorScheme
      AppVisualTheme.WHITE_STUDIO -> WhiteColorScheme
      AppVisualTheme.DARK_OLED -> DarkColorScheme
      AppVisualTheme.PIXEL_16BIT, AppVisualTheme.PIXEL_16BIT_LITE -> Pixel16BitColorScheme
  }
  val shapes = when (appVisualTheme) {
      AppVisualTheme.M3_SLIM -> M3SlimShapes
      AppVisualTheme.M3_OLED, AppVisualTheme.M3_MATTE -> M3StandardShapes
      else -> MaterialTheme.shapes
  }
  val baseDensity = LocalDensity.current
  val densityScale = com.example.layout.LayoutManager.activePreset.uiDensityScale
  val scaledDensity = remember(baseDensity.density, baseDensity.fontScale, densityScale) {
      Density(
          density = baseDensity.density * densityScale,
          fontScale = baseDensity.fontScale * densityScale
      )
  }

  val activeFontFamily = if (appVisualTheme == AppVisualTheme.PIXEL_16BIT || appVisualTheme == AppVisualTheme.PIXEL_16BIT_LITE) {
      androidx.compose.ui.text.font.FontFamily.Monospace
  } else {
      NokiaSansFontFamily
  }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, shapes = shapes) {
      CompositionLocalProvider(
          LocalDensity provides scaledDensity,
          LocalContentColor provides colorScheme.onBackground,
          LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(
              fontFamily = activeFontFamily,
              color = colorScheme.onBackground
          )
      ) {
          AeroGlassThemeWrapper(
              enabled = (appVisualTheme == AppVisualTheme.IOS26_GLASS || appVisualTheme == AppVisualTheme.AERO_GLASS || appVisualTheme == AppVisualTheme.IOS6_SKEUOMORPHIC || (com.example.AppState.bgUri != null && appVisualTheme != AppVisualTheme.WHITE_STUDIO)),
              content = content
          )
      }
  }
}
