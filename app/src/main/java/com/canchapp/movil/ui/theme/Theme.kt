package com.canchapp.movil.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Cómo usa Material 3 la paleta:
 * - `primary` (verde árbol): botones, pestañas y barras de progreso.
 * - `secondaryContainer` (negro azulado): lo seleccionado en chips, barra inferior y menú lateral.
 * - `primaryContainer` (verde tierno): fondos de lo que la persona eligió.
 * - Las superficies `surfaceContainer*` van en celeste neutro, no en el lila por defecto de Material.
 *
 * Las barras superiores usan [NegroAzulado] directamente.
 */
private val EsquemaCanchApp = lightColorScheme(
    primary = VerdeArbol,
    onPrimary = Color.White,
    primaryContainer = VerdeTierno,
    onPrimaryContainer = VerdeOscuro,
    secondary = NegroAzulado,
    onSecondary = Color.White,
    secondaryContainer = NegroAzulado,
    onSecondaryContainer = Color.White,
    tertiary = Naranja,
    onTertiary = Color.White,
    error = Rojo,
    onError = Color.White,
    background = Fondo,
    onBackground = Texto,
    surface = Superficie,
    onSurface = Texto,
    surfaceVariant = Color(0xFFE3EEF5),
    onSurfaceVariant = TextoSuave,
    surfaceContainerLowest = Superficie,
    surfaceContainerLow = Color(0xFFF7FBFD),
    surfaceContainer = Color(0xFFEFF6FA),
    surfaceContainerHigh = Color(0xFFE8F1F7),
    surfaceContainerHighest = Color(0xFFE1ECF3),
    outline = Borde,
    outlineVariant = Borde,
)

/**
 * Tema de CanchApp con Material 3.
 *
 * Usa siempre la paleta institucional: sin colores dinámicos del sistema ni modo oscuro,
 * para que cada estado se vea igual que en el panel web (app_cancha/AGENTS.md §6).
 */
@Composable
fun CanchAppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EsquemaCanchApp,
        typography = TipografiaCanchApp,
        content = content,
    )
}
