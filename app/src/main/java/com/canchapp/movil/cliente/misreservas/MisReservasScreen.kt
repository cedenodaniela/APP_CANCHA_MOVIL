package com.canchapp.movil.cliente.misreservas

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.canchapp.movil.R
import com.canchapp.movil.cliente.reservar.data.DatosBancariosDto
import com.canchapp.movil.cliente.reservar.data.EstadosReserva
import com.canchapp.movil.cliente.reservar.data.ReservaDetalleDto
import com.canchapp.movil.ui.componentes.AlVolverAPantalla
import com.canchapp.movil.ui.componentes.Aviso
import com.canchapp.movil.ui.componentes.DeslizarParaActualizar
import com.canchapp.movil.ui.componentes.DialogoCerrarSesion
import com.canchapp.movil.ui.componentes.estadoReservaVisible
import com.canchapp.movil.ui.componentes.textoDe
import com.canchapp.movil.ui.theme.CanchAppTheme
import com.canchapp.movil.ui.theme.TextoSuave
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Etiquetas para las pruebas de pantalla. */
object EtiquetasMisReservas {
    const val PROXIMAS = "misreservas_proximas"
    const val SALDO = "misreservas_saldo"
    const val HISTORIAL = "misreservas_historial"
    const val CARGAR_MAS = "misreservas_cargar_mas"
    const val REINTENTAR = "misreservas_reintentar"
    const val IR_A_RESERVAR = "misreservas_ir_a_reservar"
    const val SALIR = "misreservas_salir"
    fun tarjeta(id: Long) = "misreservas_tarjeta_$id"
}

/** Lo que la persona puede hacer en «Mis reservas». */
data class AccionesMisReservas(
    val alElegir: (PestanaMisReservas) -> Unit = {},
    val alAbrir: (reservaId: Long) -> Unit = {},
    val alCargarMas: () -> Unit = {},
    val alReintentar: () -> Unit = {},
    /** Deslizar hacia abajo para actualizar. */
    val alRefrescar: () -> Unit = {},
    val alIrAReservar: () -> Unit = {},
    val alSalir: () -> Unit = {},
)

private val LOCALE_EC: Locale = Locale.forLanguageTag("es-EC")
private val ZONA: ZoneId = ZoneId.of("America/Guayaquil")
private val FORMATO_FECHA = DateTimeFormatter.ofPattern("EEE d/MM", LOCALE_EC)
private val FORMATO_FECHA_LARGA = DateTimeFormatter.ofPattern("EEE d/MM/yyyy", LOCALE_EC)
private val FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm")

/**
 * Pantalla 5 · Mis reservas (RF-14).
 *
 * Dos pestañas: «Próximas», con las reservas vigentes, e «Historial», con las cerradas, por páginas.
 * Cada reserva muestra su estado con texto y color. Al tocarla se abre su pantalla de pago, que
 * muestra el detalle de cualquier estado.
 *
 * Se actualiza sola al volver a la pantalla (por ejemplo, después de pagar) y al deslizar hacia abajo.
 */
@Composable
fun MisReservasScreen(
    alAbrir: (reservaId: Long) -> Unit,
    alIrAReservar: () -> Unit,
    alSalir: () -> Unit,
    viewModel: MisReservasViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    AlVolverAPantalla(viewModel::alVolver)
    MisReservasContenido(
        estado = estado,
        acciones = AccionesMisReservas(
            alElegir = viewModel::elegir,
            alAbrir = alAbrir,
            alCargarMas = viewModel::cargarMas,
            alReintentar = viewModel::reintentar,
            alRefrescar = viewModel::refrescar,
            alIrAReservar = alIrAReservar,
            alSalir = alSalir,
        ),
    )
}

/** «Mis reservas» sin estado propio: se prueba y se previsualiza con cualquier [EstadoMisReservas]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MisReservasContenido(estado: EstadoMisReservas, acciones: AccionesMisReservas) {
    var confirmandoSalida by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.titulo_mis_reservas)) },
                actions = {
                    IconButton(onClick = { confirmandoSalida = true }, modifier = Modifier.testTag(EtiquetasMisReservas.SALIR)) {
                        Icon(painterResource(R.drawable.ic_salir), contentDescription = stringResource(R.string.accion_salir))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { relleno ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            estado.saldo.saldo?.let { s ->
                Text(
                    stringResource(R.string.texto_saldo_a_favor, s.saldo),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            PrimaryTabRow(selectedTabIndex = estado.pestana.ordinal) {
                Pestana(PestanaMisReservas.PROXIMAS, R.string.pestana_proximas, EtiquetasMisReservas.PROXIMAS, estado, acciones)
                Pestana(PestanaMisReservas.HISTORIAL, R.string.pestana_historial, EtiquetasMisReservas.HISTORIAL, estado, acciones)
                Pestana(PestanaMisReservas.SALDO, R.string.pestana_saldo, EtiquetasMisReservas.SALDO, estado, acciones)
            }
            DeslizarParaActualizar(estado.refrescando, acciones.alRefrescar, Modifier.fillMaxSize()) {
                if (estado.pestana == PestanaMisReservas.SALDO) Saldo(estado.saldo, acciones) else Lista(estado, acciones)
            }
        }
    }
    if (confirmandoSalida) {
        DialogoCerrarSesion(
            alConfirmar = {
                confirmandoSalida = false
                acciones.alSalir()
            },
            alCancelar = { confirmandoSalida = false },
        )
    }
}

@Composable
private fun Pestana(
    pestana: PestanaMisReservas,
    @StringRes titulo: Int,
    etiqueta: String,
    estado: EstadoMisReservas,
    acciones: AccionesMisReservas,
) {
    Tab(
        selected = estado.pestana == pestana,
        onClick = { acciones.alElegir(pestana) },
        text = { Text(stringResource(titulo)) },
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(etiqueta),
    )
}

@Composable
private fun Lista(estado: EstadoMisReservas, acciones: AccionesMisReservas) {
    val lista = estado.actual
    val proximas = estado.pestana == PestanaMisReservas.PROXIMAS
    when {
        lista.cargando -> Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { CircularProgressIndicator() }
        lista.error != null && lista.reservas.isEmpty() -> Column(
            Modifier
                .widthIn(max = 560.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Aviso(textoDe(lista.error))
            OutlinedButton(
                onClick = acciones.alReintentar,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(EtiquetasMisReservas.REINTENTAR),
            ) { Text(stringResource(R.string.accion_reintentar)) }
        }
        lista.reservas.isEmpty() -> Column(
            Modifier
                .widthIn(max = 560.dp)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(if (proximas) R.string.sin_reservas_proximas else R.string.sin_historial),
                style = MaterialTheme.typography.bodyLarge,
            )
            if (proximas) {
                Button(
                    onClick = acciones.alIrAReservar,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(EtiquetasMisReservas.IR_A_RESERVAR),
                ) { Text(stringResource(R.string.accion_reservar_cancha)) }
            }
        }
        else -> LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(lista.reservas, key = { it.id }) { r -> Tarjeta(r, proximas) { acciones.alAbrir(r.id) } }
            if (!proximas && lista.error != null) item { Aviso(textoDe(lista.error)) }
            if (!proximas && lista.hayMas) {
                item {
                    OutlinedButton(
                        onClick = acciones.alCargarMas,
                        enabled = !lista.cargandoMas,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag(EtiquetasMisReservas.CARGAR_MAS),
                    ) {
                        if (lista.cargandoMas) {
                            CircularProgressIndicator(Modifier.heightIn(max = 20.dp), strokeWidth = 2.dp)
                        } else {
                            Text(stringResource(R.string.accion_ver_mas))
                        }
                    }
                }
            }
        }
    }
}

/** Los movimientos del saldo a favor (RF-12): cada uno con su signo, su motivo y su fecha. */
@Composable
private fun Saldo(saldo: EstadoSaldo, acciones: AccionesMisReservas) {
    val datos = saldo.saldo
    when {
        saldo.cargando -> Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { CircularProgressIndicator() }
        datos == null -> Column(
            Modifier
                .widthIn(max = 560.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            saldo.error?.let { Aviso(textoDe(it)) }
            OutlinedButton(
                onClick = acciones.alReintentar,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(EtiquetasMisReservas.REINTENTAR),
            ) { Text(stringResource(R.string.accion_reintentar)) }
        }
        datos.movimientos.isEmpty() -> Text(
            stringResource(R.string.sin_movimientos_saldo),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .widthIn(max = 560.dp)
                .padding(24.dp),
        )
        else -> LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(datos.movimientos) { m ->
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(motivoMovimiento(m.tipo)), style = MaterialTheme.typography.bodyLarge)
                            fechaHora(m.fecha)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextoSuave) }
                        }
                        Text(
                            (if (m.suma) "+ $" else "− $") + m.monto,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (m.suma) MaterialTheme.colorScheme.primary else TextoSuave,
                        )
                    }
                }
            }
        }
    }
}

private fun motivoMovimiento(tipo: String): Int = when (tipo) {
    "USO" -> R.string.movimiento_uso
    "DEVOLUCION" -> R.string.movimiento_devolucion
    else -> R.string.movimiento_cancelacion
}

/** «dom 30/11/2026 · 15:10», en la zona del complejo. */
private fun fechaHora(instante: String): String? = runCatching {
    val enCalceta = Instant.parse(instante).atZone(ZONA)
    enCalceta.format(FORMATO_FECHA_LARGA).replaceFirstChar { it.titlecase(LOCALE_EC) } + " · " + enCalceta.format(FORMATO_HORA)
}.getOrNull()

/** Una reserva con su estado en texto y en color (nunca solo color). */
@Composable
private fun Tarjeta(r: ReservaDetalleDto, proxima: Boolean, alAbrir: () -> Unit) {
    val estado = estadoReservaVisible(r.estado)
    OutlinedCard(
        onClick = alAbrir,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(EtiquetasMisReservas.tarjeta(r.id)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(r.cancha, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("$${r.total}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary)
            }
            Text("${fecha(r.fecha, proxima)} · ${r.inicio} – ${r.fin}", style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(estado.texto), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                color = estado.color)
            if (r.estado == EstadosReserva.PENDIENTE_COMPROBANTE) {
                hora(r.venceComprobanteEn)?.let {
                    Text(stringResource(R.string.texto_vence_comprobante, it), style = MaterialTheme.typography.bodySmall, color = TextoSuave)
                }
            }
            if (r.estado == EstadosReserva.RECHAZADA && !r.motivoRechazo.isNullOrBlank()) {
                Text(r.motivoRechazo, style = MaterialTheme.typography.bodySmall, color = TextoSuave)
            }
        }
    }
}

/** «Hoy», «Mañana» o «dom 30/11» para las próximas; con el año en el historial. Es solo formato. */
@Composable
private fun fecha(texto: String, proxima: Boolean): String {
    val dia = runCatching { LocalDate.parse(texto) }.getOrNull() ?: return texto
    val hoy = LocalDate.now(ZONA)
    return when {
        proxima && dia == hoy -> stringResource(R.string.fecha_hoy)
        proxima && dia == hoy.plusDays(1) -> stringResource(R.string.fecha_manana)
        else -> dia.format(if (proxima) FORMATO_FECHA else FORMATO_FECHA_LARGA).replaceFirstChar { it.titlecase(LOCALE_EC) }
    }
}

private fun hora(instante: String?): String? =
    instante?.let { runCatching { Instant.parse(it).atZone(ZONA).format(FORMATO_HORA) }.getOrNull() }

private val BANCO = DatosBancariosDto("Banco Pichincha", "AHORROS", "2201234567", "Complejo Deportivo Calceta")

private fun previa(id: Long, estado: String, fecha: String) = ReservaDetalleDto(
    id = id, canchaId = 1, cancha = "Cancha 1", fecha = fecha, inicio = "18:00", fin = "19:00", estado = estado,
    metodoPago = "TRANSFERENCIA", total = "25.00", venceComprobanteEn = "2099-01-01T23:05:00Z", datosBancarios = BANCO,
)

@Preview(showSystemUi = true)
@Composable
private fun MisReservasPreview() {
    CanchAppTheme {
        MisReservasContenido(
            EstadoMisReservas(
                proximas = ListaReservas(
                    cargada = true,
                    reservas = listOf(
                        previa(1, EstadosReserva.PENDIENTE_COMPROBANTE, "2026-11-29"),
                        previa(2, EstadosReserva.EN_VERIFICACION, "2026-11-30"),
                        previa(3, EstadosReserva.PAGADA, "2026-12-01"),
                    ),
                ),
            ),
            AccionesMisReservas(),
        )
    }
}
