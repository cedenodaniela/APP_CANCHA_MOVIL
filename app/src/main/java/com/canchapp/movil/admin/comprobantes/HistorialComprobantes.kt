package com.canchapp.movil.admin.comprobantes

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.canchapp.movil.R
import com.canchapp.movil.admin.comprobantes.data.ComprobanteHistorialDto
import com.canchapp.movil.admin.comprobantes.data.FiltroHistorial
import com.canchapp.movil.ui.componentes.AlVolverAPantalla
import com.canchapp.movil.ui.componentes.Aviso
import com.canchapp.movil.ui.componentes.DeslizarParaActualizar
import com.canchapp.movil.ui.componentes.textoDe
import com.canchapp.movil.ui.theme.Naranja
import com.canchapp.movil.ui.theme.Rojo
import com.canchapp.movil.ui.theme.TextoSuave
import com.canchapp.movil.ui.theme.Verde
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Etiquetas para las pruebas de pantalla. */
object EtiquetasHistorial {
    const val REINTENTAR = "historial_reintentar"
    const val CARGAR_MAS = "historial_cargar_mas"
    fun filtro(f: FiltroHistorial) = "historial_filtro_${f.name}"
    fun tarjeta(reservaId: Long) = "historial_tarjeta_$reservaId"
}

private val LOCALE_EC: Locale = Locale.forLanguageTag("es-EC")
private val ZONA: ZoneId = ZoneId.of("America/Guayaquil")
private val FORMATO_DIA = DateTimeFormatter.ofPattern("EEE d MMM", LOCALE_EC)
private val FORMATO_MOMENTO = DateTimeFormatter.ofPattern("d MMM · HH:mm", LOCALE_EC).withZone(ZONA)

/**
 * Pestaña «Historial» de Comprobantes (RF-09): los comprobantes aprobados y rechazados, con quién y cuándo
 * los revisó. Solo para consultar; se actualiza al volver y con deslizar hacia abajo.
 */
@Composable
fun HistorialComprobantesScreen(viewModel: HistorialComprobantesViewModel = hiltViewModel()) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    AlVolverAPantalla(viewModel::alVolver)
    HistorialComprobantesContenido(
        estado = estado,
        alElegir = viewModel::elegir,
        alRecargar = viewModel::recargar,
        alRefrescar = viewModel::refrescar,
        alCargarMas = viewModel::cargarMas,
        alAbrir = viewModel::abrir,
        alCerrar = viewModel::cerrar,
        urlImagen = viewModel::urlImagen,
    )
}

/** Historial sin estado propio: se prueba y se previsualiza con cualquier [EstadoHistorial]. */
@Composable
fun HistorialComprobantesContenido(
    estado: EstadoHistorial,
    alElegir: (FiltroHistorial) -> Unit = {},
    alRecargar: () -> Unit = {},
    alRefrescar: () -> Unit = {},
    alCargarMas: () -> Unit = {},
    alAbrir: (ComprobanteHistorialDto) -> Unit = {},
    alCerrar: () -> Unit = {},
    urlImagen: (Long) -> String = { "" },
) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FiltroHistorial.entries.forEach { f ->
                FilterChip(
                    selected = f == estado.filtro,
                    onClick = { alElegir(f) },
                    label = { Text(stringResource(textoFiltro(f))) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(EtiquetasHistorial.filtro(f)),
                )
            }
        }
        DeslizarParaActualizar(estado.refrescando, alRefrescar, Modifier.fillMaxSize()) {
            when {
                estado.cargando && estado.comprobantes.isEmpty() -> CircularProgressIndicator(Modifier.padding(32.dp))
                estado.error != null && estado.comprobantes.isEmpty() -> Column(
                    Modifier
                        .widthIn(max = 560.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Aviso(textoDe(estado.error))
                    OutlinedButton(
                        onClick = alRecargar,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag(EtiquetasHistorial.REINTENTAR),
                    ) { Text(stringResource(R.string.accion_reintentar)) }
                }
                estado.comprobantes.isEmpty() -> Text(
                    stringResource(R.string.historial_vacio),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                )
                else -> LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(estado.comprobantes, key = { it.reservaId }) { c -> TarjetaHistorial(c) { alAbrir(c) } }
                    if (estado.hayMas) {
                        item(key = "mas") {
                            OutlinedButton(
                                onClick = alCargarMas,
                                enabled = !estado.cargandoMas,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag(EtiquetasHistorial.CARGAR_MAS),
                            ) {
                                Text(stringResource(if (estado.cargandoMas) R.string.texto_cargando else R.string.accion_ver_anteriores))
                            }
                        }
                    }
                }
            }
        }
    }
    estado.seleccionado?.let { DetalleHistorial(it, urlImagen, alCerrar) }
}

private fun textoFiltro(f: FiltroHistorial) = when (f) {
    FiltroHistorial.TODOS -> R.string.filtro_todos
    FiltroHistorial.APROBADOS -> R.string.filtro_aprobados
    FiltroHistorial.RECHAZADOS -> R.string.filtro_rechazados
}

@Composable
private fun TarjetaHistorial(c: ComprobanteHistorialDto, alAbrir: () -> Unit) {
    OutlinedCard(
        onClick = alAbrir,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(EtiquetasHistorial.tarjeta(c.reservaId)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(c.cliente, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                EtiquetaResultado(c.resultado)
            }
            Text(horario(c), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.historial_monto, c.montoEsperado ?: c.total), style = MaterialTheme.typography.bodyMedium)
            revision(c)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextoSuave) }
        }
    }
}

/** El resultado con texto y color, nunca solo color (AGENTS.md §6). */
@Composable
private fun EtiquetaResultado(resultado: String?) {
    val (texto, color) = when (resultado) {
        "APROBADO" -> R.string.resultado_aprobado to Verde
        "RECHAZADO" -> R.string.resultado_rechazado to Rojo
        else -> R.string.resultado_por_revisar to Naranja
    }
    Text(
        stringResource(texto),
        modifier = Modifier
            .background(color, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
    )
}

@Composable
private fun DetalleHistorial(c: ComprobanteHistorialDto, urlImagen: (Long) -> String, alCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(c.cliente) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EtiquetaResultado(c.resultado)
                Text(horario(c), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.historial_monto, c.montoEsperado ?: c.total), style = MaterialTheme.typography.bodyMedium)
                c.telefono?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextoSuave) }
                momento(c.subidoEn)?.let {
                    Text(stringResource(R.string.historial_subido, it), style = MaterialTheme.typography.bodySmall, color = TextoSuave)
                }
                revision(c)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextoSuave) }
                c.motivoRechazo?.let {
                    Text(stringResource(R.string.historial_motivo, it), style = MaterialTheme.typography.bodyMedium, color = Rojo)
                }
                AsyncImage(
                    model = urlImagen(c.reservaId),
                    contentDescription = stringResource(R.string.descripcion_comprobante_de, c.cliente),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp, max = 420.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text(stringResource(R.string.accion_cerrar)) } },
    )
}

/** «Cancha 1 · sáb 5 dic · 18:00–19:00». */
@Composable
private fun horario(c: ComprobanteHistorialDto): String {
    val dia = runCatching { LocalDate.parse(c.fecha).format(FORMATO_DIA) }.getOrDefault(c.fecha)
    return stringResource(R.string.historial_horario, c.cancha, dia, c.inicio, c.fin)
}

/** «Revisado por Daniela · 5 dic · 18:20», o solo el nombre o la fecha si falta uno. */
@Composable
private fun revision(c: ComprobanteHistorialDto): String? {
    val cuando = momento(c.revisadoEn)
    return when {
        c.revisadoPor != null && cuando != null -> stringResource(R.string.historial_revisado_por_el, c.revisadoPor, cuando)
        c.revisadoPor != null -> stringResource(R.string.historial_revisado_por, c.revisadoPor)
        cuando != null -> stringResource(R.string.historial_revisado_el, cuando)
        else -> null
    }
}

private fun momento(instante: String?): String? =
    instante?.let { runCatching { FORMATO_MOMENTO.format(Instant.parse(it)) }.getOrNull() }
