package com.canchapp.movil.cliente.reservar

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.canchapp.movil.R
import com.canchapp.movil.cliente.reservar.data.BloqueDisponibleDto
import com.canchapp.movil.cliente.reservar.data.CanchaDisponibleDto
import com.canchapp.movil.cliente.reservar.data.ReservaDetalleDto
import com.canchapp.movil.core.red.MensajeError
import com.canchapp.movil.ui.componentes.Aviso
import com.canchapp.movil.ui.componentes.AlVolverAPantalla
import com.canchapp.movil.ui.componentes.BotonMenu
import com.canchapp.movil.ui.componentes.DeslizarParaActualizar
import com.canchapp.movil.ui.componentes.DialogoCerrarSesion
import com.canchapp.movil.ui.componentes.textoDe
import com.canchapp.movil.ui.theme.Borde
import com.canchapp.movil.ui.theme.Naranja
import com.canchapp.movil.ui.theme.CanchAppTheme
import com.canchapp.movil.ui.theme.Superficie
import com.canchapp.movil.ui.theme.TextoSuave
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.canchapp.movil.ui.theme.NegroAzulado
import com.canchapp.movil.ui.theme.VerdeTierno
import com.canchapp.movil.ui.theme.VerdeOscuro
import com.canchapp.movil.ui.theme.VerdeArbol
import com.canchapp.movil.ui.theme.Celeste

/** Etiquetas para las pruebas de pantalla. */
object EtiquetasDisponibilidad {
    const val REINTENTAR = "disponibilidad_reintentar"
    const val CONTINUAR = "disponibilidad_continuar"
    const val PAGAR_EN_CURSO = "disponibilidad_pagar_en_curso"
    fun fecha(fecha: LocalDate) = "disponibilidad_fecha_$fecha"
    fun cancha(id: Long) = "disponibilidad_cancha_$id"
    fun bloque(inicio: String) = "disponibilidad_bloque_$inicio"
}

/** Lo que la persona puede hacer en la pantalla de disponibilidad. */
data class AccionesDisponibilidad(
    /** Abre el menú lateral del cliente, donde está «Salir». */
    val alAbrirMenu: () -> Unit = {},
    val alCambiarFecha: (LocalDate) -> Unit = {},
    val alCambiarCancha: (Long) -> Unit = {},
    val alTocarBloque: (String) -> Unit = {},
    val alReintentar: () -> Unit = {},
    /** Deslizar hacia abajo para actualizar. */
    val alRefrescar: () -> Unit = {},
    val alContinuar: () -> Unit = {},
    val alPagar: (reservaId: Long) -> Unit = {},
)

private val LOCALE_EC: Locale = Locale.forLanguageTag("es-EC")

/** «sáb 30/11» para las fechas que no son hoy ni mañana. */
private val FORMATO_FECHA = DateTimeFormatter.ofPattern("EEE dd/MM", LOCALE_EC)

/** Bloques por fila de la grilla: tres caben con holgura en un celular de 360 dp. */
private const val COLUMNAS = 3

private val ZONA_COMPLEJO: ZoneId = ZoneId.of("America/Guayaquil")
private val FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm")

/**
 * Pantalla 2 · Disponibilidad (RF-06).
 *
 * Fechas y canchas como chips (un toque cada una, RNF-05) y la grilla de bloques con color **y**
 * texto: libre, ocupado o elegido. Todo lo que se muestra lo manda el backend.
 */
@Composable
fun DisponibilidadScreen(
    alAbrirMenu: () -> Unit,
    alContinuar: (canchaId: Long, fecha: String, bloques: List<String>) -> Unit,
    alPagar: (reservaId: Long) -> Unit,
    viewModel: DisponibilidadViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    // Al volver (de la confirmación, del pago, de otra sección o del fondo) la grilla se vuelve a consultar.
    AlVolverAPantalla(viewModel::alVolver)
    DisponibilidadContenido(
        estado = estado,
        acciones = AccionesDisponibilidad(
            alAbrirMenu = alAbrirMenu,
            alCambiarFecha = viewModel::cambiarFecha,
            alCambiarCancha = viewModel::cambiarCancha,
            alTocarBloque = viewModel::alternarBloque,
            alReintentar = viewModel::reintentar,
            alRefrescar = viewModel::refrescar,
            alPagar = alPagar,
            alContinuar = {
                val cancha = estado.cancha
                val fecha = estado.fecha
                if (cancha != null && fecha != null && estado.seleccionados.isNotEmpty()) {
                    alContinuar(cancha.id, fecha.toString(), estado.seleccionados.sorted())
                }
            },
        ),
    )
}

/** Disponibilidad sin estado propio: se prueba y se previsualiza con cualquier [EstadoDisponibilidad]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisponibilidadContenido(estado: EstadoDisponibilidad, acciones: AccionesDisponibilidad) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.titulo_reservar)) },
                navigationIcon = { BotonMenu(acciones.alAbrirMenu) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NegroAzulado,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
        bottomBar = {
            if (estado.seleccionados.isNotEmpty()) {
                Surface(shadowElevation = 8.dp) {
                    Button(
                        onClick = acciones.alContinuar,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(16.dp)
                            .heightIn(min = 52.dp)
                            .testTag(EtiquetasDisponibilidad.CONTINUAR),
                    ) {
                        Text(
                            pluralStringResource(
                                R.plurals.accion_continuar_bloques,
                                estado.seleccionados.size,
                                estado.seleccionados.size,
                            ),
                        )
                    }
                }
            }
        },
    ) { relleno ->
        DeslizarParaActualizar(
            refrescando = estado.refrescando,
            alRefrescar = acciones.alRefrescar,
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno),
        ) {
            // Sin fechas todavía no hay nada que mostrar: la primera consulta ocupa toda la pantalla.
            if (estado.fechasPermitidas.isEmpty()) {
                when {
                    estado.error != null -> ErrorDeCarga(estado.error, acciones.alReintentar)
                    else -> Cargando()
                }
            } else {
                Disponible(estado, acciones)
            }
        }
    }
}

@Composable
private fun Disponible(estado: EstadoDisponibilidad, acciones: AccionesDisponibilidad) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        estado.enCurso.forEach { reserva -> ReservaEnCurso(reserva) { acciones.alPagar(reserva.id) } }

        Titulo(R.string.selector_fecha)
        FilaDeChips {
            estado.fechasPermitidas.forEachIndexed { i, fecha ->
                FilterChip(
                    selected = fecha == estado.fecha,
                    onClick = { acciones.alCambiarFecha(fecha) },
                    label = { Text(etiquetaFecha(i, fecha)) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(EtiquetasDisponibilidad.fecha(fecha)),
                )
            }
        }

        if (estado.canchas.size > 1) {
            Titulo(R.string.selector_cancha)
            FilaDeChips {
                estado.canchas.forEach { cancha ->
                    FilterChip(
                        selected = cancha.id == estado.cancha?.id,
                        onClick = { acciones.alCambiarCancha(cancha.id) },
                        label = { Text(cancha.nombre) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(EtiquetasDisponibilidad.cancha(cancha.id)),
                    )
                }
            }
        }

        val cancha = estado.cancha
        when {
            estado.cargando -> Cargando()
            estado.error != null -> ErrorDeCarga(estado.error, acciones.alReintentar)
            cancha == null -> Text(stringResource(R.string.sin_canchas_disponibles), style = MaterialTheme.typography.bodyLarge)
            cancha.bloques.isEmpty() -> Text(stringResource(R.string.sin_disponibilidad), style = MaterialTheme.typography.bodyLarge)
            else -> {
                if (estado.canchas.size == 1) {
                    Text(cancha.nombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Grilla(cancha.bloques, estado.seleccionados, acciones.alTocarBloque)
            }
        }
    }
}

/** Aviso de una reserva que espera su comprobante, con el estado en texto y en color (naranja = pendiente). */
@Composable
private fun ReservaEnCurso(reserva: ReservaDetalleDto, alPagar: () -> Unit) {
    val hora = reserva.venceComprobanteEn
        ?.let { runCatching { Instant.parse(it).atZone(ZONA_COMPLEJO).format(FORMATO_HORA) }.getOrNull() }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Superficie,
        border = BorderStroke(2.dp, Naranja),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.titulo_reserva_en_curso),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Naranja,
            )
            Text(
                stringResource(R.string.detalle_reserva_en_curso, reserva.cancha, reserva.inicio, reserva.fin, reserva.total),
                style = MaterialTheme.typography.bodyLarge,
            )
            hora?.let { Text(stringResource(R.string.texto_vence_comprobante, it), style = MaterialTheme.typography.bodyMedium) }
            Button(
                onClick = alPagar,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(EtiquetasDisponibilidad.PAGAR_EN_CURSO),
            ) { Text(stringResource(R.string.accion_subir_comprobante)) }
        }
    }
}

@Composable
private fun Titulo(texto: Int) {
    Text(stringResource(texto), style = MaterialTheme.typography.titleSmall, color = TextoSuave)
}

@Composable
private fun FilaDeChips(contenido: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { contenido() }
}

/** La primera fecha permitida es hoy y la segunda mañana: así las manda el backend (RN-02). */
@Composable
private fun etiquetaFecha(indice: Int, fecha: LocalDate): String = when (indice) {
    0 -> stringResource(R.string.fecha_hoy)
    1 -> stringResource(R.string.fecha_manana)
    else -> fecha.format(FORMATO_FECHA).replaceFirstChar { it.titlecase(LOCALE_EC) }
}

@Composable
private fun Grilla(bloques: List<BloqueDisponibleDto>, seleccionados: Set<String>, alTocar: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        bloques.chunked(COLUMNAS).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fila.forEach { bloque ->
                    CeldaBloque(bloque, bloque.inicio in seleccionados, alTocar, Modifier.weight(1f))
                }
                // Huecos para que la última fila no estire sus celdas.
                repeat(COLUMNAS - fila.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * Un bloque con color y texto (no solo color): libre, ocupado (otra reserva), bloqueado (lo cerró el
 * administrador, con candado) o elegido, y su precio. Ocupado y bloqueado no se pueden tocar. El motivo de
 * un bloqueo no se muestra: es información interna del complejo.
 */
@Composable
private fun CeldaBloque(
    bloque: BloqueDisponibleDto,
    elegido: Boolean,
    alTocar: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val (fondo, contenido, borde) = when {
        bloque.bloqueado -> Triple(FondoBloqueado, NegroAzulado, BorderStroke(1.dp, TextoSuave))
        bloque.ocupado -> Triple(Borde, TextoSuave, null)
        elegido -> Triple(VerdeTierno, VerdeOscuro, BorderStroke(2.dp, VerdeArbol))
        else -> Triple(Superficie, NegroAzulado, BorderStroke(1.dp, Celeste))
    }
    val estadoTexto = stringResource(
        when {
            bloque.bloqueado -> R.string.bloqueado
            bloque.ocupado -> R.string.ocupado
            elegido -> R.string.bloque_elegido
            else -> R.string.libre
        },
    )
    Surface(
        onClick = { alTocar(bloque.inicio) },
        enabled = !bloque.ocupado,
        shape = RoundedCornerShape(8.dp),
        color = fondo,
        contentColor = contenido,
        border = borde,
        modifier = modifier
            .heightIn(min = 64.dp)
            .testTag(EtiquetasDisponibilidad.bloque(bloque.inicio)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("${bloque.inicio} – ${bloque.fin}", style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (bloque.bloqueado) {
                    Icon(painterResource(R.drawable.ic_candado), contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    if (bloque.ocupado) estadoTexto else "$estadoTexto · $${bloque.precio}",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Fondo de un bloque bloqueado: gris neutro, distinto del celeste de un bloque reservado. */
private val FondoBloqueado = Color(0xFFDDE1E6)

@Composable
private fun Cargando() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.cargando_disponibilidad), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ErrorDeCarga(error: MensajeError, alReintentar: () -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(max = 560.dp)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Aviso(textoDe(error))
        OutlinedButton(
            onClick = alReintentar,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(EtiquetasDisponibilidad.REINTENTAR),
        ) {
            Text(stringResource(R.string.accion_reintentar))
        }
    }
}

@Preview(showSystemUi = true)
@Composable
private fun DisponibilidadPreview() {
    val hoy = LocalDate.of(2026, 11, 28)
    CanchAppTheme {
        DisponibilidadContenido(
            estado = EstadoDisponibilidad(
                cargando = false,
                fecha = hoy,
                fechasPermitidas = (0L..3L).map(hoy::plusDays),
                canchas = listOf(
                    CanchaDisponibleDto(
                        1,
                        "Cancha 1",
                        listOf(
                            BloqueDisponibleDto("16:00", "17:00", true, "20.00", "BLOQUEADO"),
                            BloqueDisponibleDto("17:00", "18:00", false, "20.00"),
                            BloqueDisponibleDto("18:00", "19:00", true, "25.00", "RESERVADO"),
                            BloqueDisponibleDto("19:00", "20:00", false, "25.00"),
                        ),
                    ),
                    CanchaDisponibleDto(2, "Cancha 2", emptyList()),
                ),
                canchaId = 1,
                seleccionados = setOf("17:00"),
            ),
            acciones = AccionesDisponibilidad(),
        )
    }
}
