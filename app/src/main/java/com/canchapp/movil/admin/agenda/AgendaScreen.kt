package com.canchapp.movil.admin.agenda

import com.canchapp.movil.core.red.RelojServidor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.canchapp.movil.R
import com.canchapp.movil.admin.agenda.data.AgendaDto
import com.canchapp.movil.admin.agenda.data.BloqueoAgendaDto
import com.canchapp.movil.admin.agenda.data.CanchaAgendaDto
import com.canchapp.movil.admin.agenda.data.ReservaAgendaDto
import com.canchapp.movil.ui.componentes.AlVolverAPantalla
import com.canchapp.movil.ui.componentes.Aviso
import com.canchapp.movil.ui.componentes.DeslizarParaActualizar
import com.canchapp.movil.ui.componentes.BotonMenu
import com.canchapp.movil.ui.componentes.TipoAviso
import com.canchapp.movil.ui.componentes.estadoReservaVisible
import com.canchapp.movil.ui.componentes.textoDe
import com.canchapp.movil.ui.theme.Borde
import com.canchapp.movil.ui.theme.CanchAppTheme
import com.canchapp.movil.ui.theme.Rojo
import com.canchapp.movil.ui.theme.TextoSuave
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.canchapp.movil.ui.theme.NegroAzulado

/** Etiquetas para las pruebas de pantalla. */
object EtiquetasAgenda {
    const val ANTERIOR = "agenda_anterior"
    const val SIGUIENTE = "agenda_siguiente"
    const val HOY = "agenda_hoy"
    const val REINTENTAR = "agenda_reintentar"
    const val REGISTRAR_PAGO = "agenda_registrar_pago"
    const val NO_ASISTIO = "agenda_no_asistio"
    const val INASISTENCIA_DESDE_INICIO = "agenda_inasistencia_desde_inicio"
    const val CONFIRMAR = "agenda_confirmar"
    fun reserva(id: Long) = "agenda_reserva_$id"
}

/** Lo que el administrador puede hacer en la agenda. */
data class AccionesAgenda(
    val alAbrirMenu: () -> Unit = {},
    val alAnterior: () -> Unit = {},
    val alSiguiente: () -> Unit = {},
    val alHoy: () -> Unit = {},
    /** «Reintentar» después de un error. */
    val alActualizar: () -> Unit = {},
    /** Deslizar hacia abajo para actualizar. */
    val alRefrescar: () -> Unit = {},
    val alAbrir: (ReservaAgendaDto) -> Unit = {},
    val alCerrar: () -> Unit = {},
    val alRegistrarPago: () -> Unit = {},
    val alMarcarInasistencia: () -> Unit = {},
)

private val LOCALE_EC: Locale = Locale.forLanguageTag("es-EC")
private val ZONA: ZoneId = ZoneId.of("America/Guayaquil")
private val FORMATO_FECHA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", LOCALE_EC)

/**
 * Pantalla 7 · Agenda del día (RF-15).
 *
 * Por cancha, las reservas del día en orden de hora, con el cliente, el estado (texto y color) y lo que
 * hay que cobrar, y los horarios bloqueados. Se puede pasar al día anterior o al siguiente.
 */
@Composable
fun AgendaScreen(alAbrirMenu: () -> Unit, viewModel: AgendaViewModel = hiltViewModel()) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    AlVolverAPantalla(viewModel::alVolver)
    AgendaContenido(
        estado = estado,
        acciones = AccionesAgenda(
            alAbrirMenu = alAbrirMenu,
            alAnterior = { viewModel.diaAnterior() },
            alSiguiente = { viewModel.diaSiguiente() },
            alHoy = viewModel::hoy,
            alActualizar = viewModel::recargar,
            alRefrescar = viewModel::refrescar,
            alAbrir = viewModel::abrir,
            alCerrar = viewModel::cerrar,
            alRegistrarPago = viewModel::registrarPago,
            alMarcarInasistencia = viewModel::marcarInasistencia,
        ),
    )
}

/** Agenda sin estado propio: se prueba y se previsualiza con cualquier [EstadoAgenda]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaContenido(estado: EstadoAgenda, acciones: AccionesAgenda) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.titulo_agenda)) },
                navigationIcon = { BotonMenu(acciones.alAbrirMenu) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NegroAzulado,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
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
            SelectorDia(estado, acciones)
            when (estado.ultimoCobro) {
                Cobro.PAGO -> Aviso(stringResource(R.string.texto_pago_registrado), Modifier.padding(horizontal = 16.dp), TipoAviso.EXITO)
                Cobro.INASISTENCIA -> Aviso(stringResource(R.string.texto_inasistencia_registrada), Modifier.padding(horizontal = 16.dp), TipoAviso.EXITO)
                null -> Unit
            }
            val agenda = estado.agenda
            DeslizarParaActualizar(estado.refrescando, acciones.alRefrescar, Modifier.fillMaxSize()) {
            when {
                estado.cargando && agenda == null -> Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) {
                    CircularProgressIndicator()
                }
                estado.error != null -> Column(
                    Modifier
                        .widthIn(max = 560.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Aviso(textoDe(estado.error))
                    OutlinedButton(
                        onClick = acciones.alActualizar,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag(EtiquetasAgenda.REINTENTAR),
                    ) { Text(stringResource(R.string.accion_reintentar)) }
                }
                agenda != null -> Canchas(agenda, acciones)
            }
            }
        }
    }

    estado.seleccionada?.let { DetalleReserva(it, estado, acciones) }
}

@Composable
private fun SelectorDia(estado: EstadoAgenda, acciones: AccionesAgenda) {
    val fecha = estado.fecha
    val esHoy = fecha == RelojServidor.hoy()
    Row(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = acciones.alAnterior, enabled = fecha != null, modifier = Modifier.testTag(EtiquetasAgenda.ANTERIOR)) {
            Icon(painterResource(R.drawable.ic_atras), contentDescription = stringResource(R.string.accion_dia_anterior))
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                fecha?.format(FORMATO_FECHA)?.replaceFirstChar { it.titlecase(LOCALE_EC) }.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            if (esHoy) {
                Text(stringResource(R.string.fecha_hoy), style = MaterialTheme.typography.labelMedium, color = TextoSuave)
            } else if (fecha != null) {
                TextButton(onClick = acciones.alHoy, modifier = Modifier.testTag(EtiquetasAgenda.HOY)) {
                    Text(stringResource(R.string.accion_ir_a_hoy))
                }
            }
        }
        IconButton(onClick = acciones.alSiguiente, enabled = fecha != null, modifier = Modifier.testTag(EtiquetasAgenda.SIGUIENTE)) {
            Icon(
                painterResource(R.drawable.ic_atras),
                contentDescription = stringResource(R.string.accion_dia_siguiente),
                modifier = Modifier.rotate(180f),
            )
        }
    }
}

/** Un renglón de la agenda: una reserva o un bloqueo, ordenados por hora de inicio. */
private sealed interface Renglon {
    val inicio: String

    data class DeReserva(val reserva: ReservaAgendaDto) : Renglon {
        override val inicio get() = reserva.inicio
    }

    data class DeBloqueo(val bloqueo: BloqueoAgendaDto) : Renglon {
        override val inicio get() = bloqueo.inicio
    }
}

@Composable
private fun Canchas(agenda: AgendaDto, acciones: AccionesAgenda) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        agenda.canchas.forEach { cancha ->
            item(key = "cancha_${cancha.id}") { EncabezadoCancha(cancha) }
            // «HH:mm» ordena bien como texto; el orden de cada lista ya lo manda el backend.
            val renglones = (cancha.reservas.map { Renglon.DeReserva(it) } + cancha.bloqueos.map { Renglon.DeBloqueo(it) })
                .sortedBy { it.inicio }
            if (renglones.isEmpty()) {
                item(key = "vacia_${cancha.id}") {
                    Text(stringResource(R.string.agenda_sin_reservas), style = MaterialTheme.typography.bodyMedium, color = TextoSuave)
                }
            }
            items(renglones, key = { r ->
                when (r) {
                    is Renglon.DeReserva -> "reserva_${r.reserva.id}"
                    is Renglon.DeBloqueo -> "bloqueo_${cancha.id}_${r.bloqueo.id}"
                }
            }) { r ->
                when (r) {
                    is Renglon.DeReserva -> TarjetaReserva(r.reserva) { acciones.alAbrir(r.reserva) }
                    is Renglon.DeBloqueo -> FilaBloqueo(r.bloqueo)
                }
            }
        }
        if (agenda.canchas.isEmpty()) {
            item { Text(stringResource(R.string.sin_canchas_disponibles), style = MaterialTheme.typography.bodyLarge) }
        }
    }
}

@Composable
private fun EncabezadoCancha(cancha: CanchaAgendaDto) {
    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(cancha.nombre, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold)
        if (!cancha.activa) {
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.estado_inactiva), style = MaterialTheme.typography.labelMedium, color = TextoSuave)
        }
    }
}

@Composable
private fun TarjetaReserva(r: ReservaAgendaDto, alAbrir: () -> Unit) {
    val estado = estadoReservaVisible(r.estado)
    OutlinedCard(
        onClick = alAbrir,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(EtiquetasAgenda.reserva(r.id)),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.widthIn(min = 64.dp)) {
                Text(r.inicio, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(r.fin, style = MaterialTheme.typography.bodySmall, color = TextoSuave)
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(r.cliente, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(stringResource(estado.texto), style = MaterialTheme.typography.labelLarge, color = estado.color,
                    fontWeight = FontWeight.SemiBold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("$${r.total}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(metodo(r.metodoPago)), style = MaterialTheme.typography.bodySmall, color = TextoSuave)
            }
        }
    }
}

@Composable
private fun FilaBloqueo(b: BloqueoAgendaDto) {
    Surface(shape = RoundedCornerShape(8.dp), color = Borde, modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.agenda_bloqueado, b.inicio, b.fin, b.motivo),
            style = MaterialTheme.typography.bodyMedium,
            color = TextoSuave,
            modifier = Modifier.padding(12.dp),
        )
    }
}

/**
 * Detalle de una reserva. Una en efectivo confirmada o por cerrar ofrece «Registrar pago» y, desde la
 * hora de inicio, «No asistió» (RF-10, DERCAS 0.8), siempre con confirmación: las dos son definitivas.
 * Qué acción está disponible lo dice el backend; la app no compara horas.
 */
@Composable
private fun DetalleReserva(r: ReservaAgendaDto, estadoAgenda: EstadoAgenda, acciones: AccionesAgenda) {
    val estado = estadoReservaVisible(r.estado)
    val porCobrar = r.cobrable
    var confirmando by rememberSaveable(r.id) { mutableStateOf<Cobro?>(null) }

    AlertDialog(
        onDismissRequest = acciones.alCerrar,
        title = { Text("${r.inicio} – ${r.fin}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(r.cliente, style = MaterialTheme.typography.titleMedium)
                r.telefono?.let { Text(stringResource(R.string.agenda_telefono, it), style = MaterialTheme.typography.bodyMedium) }
                Text(stringResource(estado.texto), color = estado.color, fontWeight = FontWeight.SemiBold)
                Text("${stringResource(metodo(r.metodoPago))} · $${r.total}", style = MaterialTheme.typography.bodyMedium)
                estadoAgenda.errorCobro?.let { Aviso(textoDe(it)) }
                if (porCobrar) {
                    Button(
                        onClick = { confirmando = Cobro.PAGO },
                        enabled = !estadoAgenda.cobrando,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag(EtiquetasAgenda.REGISTRAR_PAGO),
                    ) { Text(stringResource(R.string.accion_registrar_pago, r.montoAPagar ?: r.total)) }
                    if (r.inasistenciaMarcable) {
                        OutlinedButton(
                            onClick = { confirmando = Cobro.INASISTENCIA },
                            enabled = !estadoAgenda.cobrando,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Rojo),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag(EtiquetasAgenda.NO_ASISTIO),
                        ) { Text(stringResource(R.string.accion_no_asistio)) }
                    } else {
                        Text(
                            stringResource(R.string.agenda_inasistencia_desde_inicio, r.inicio),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextoSuave,
                            modifier = Modifier.testTag(EtiquetasAgenda.INASISTENCIA_DESDE_INICIO),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = acciones.alCerrar) { Text(stringResource(R.string.accion_cerrar)) } },
    )

    confirmando?.let { cobro ->
        AlertDialog(
            onDismissRequest = { confirmando = null },
            title = {
                Text(stringResource(if (cobro == Cobro.PAGO) R.string.titulo_registrar_pago else R.string.titulo_marcar_inasistencia))
            },
            text = {
                Text(
                    if (cobro == Cobro.PAGO) {
                        stringResource(R.string.texto_registrar_pago, r.montoAPagar ?: r.total, r.cliente)
                    } else {
                        stringResource(R.string.texto_marcar_inasistencia, r.cliente)
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmando = null
                        if (cobro == Cobro.PAGO) acciones.alRegistrarPago() else acciones.alMarcarInasistencia()
                    },
                    modifier = Modifier.testTag(EtiquetasAgenda.CONFIRMAR),
                ) { Text(stringResource(R.string.accion_confirmar)) }
            },
            dismissButton = { TextButton(onClick = { confirmando = null }) { Text(stringResource(R.string.accion_cancelar)) } },
        )
    }
}

private fun metodo(metodoPago: String): Int = when (metodoPago) {
    "EFECTIVO" -> R.string.pago_efectivo
    "SALDO_FAVOR" -> R.string.pago_saldo
    else -> R.string.pago_transferencia
}

@Preview(showSystemUi = true)
@Composable
private fun AgendaPreview() {
    val hoy = LocalDate.of(2026, 11, 28)
    CanchAppTheme {
        AgendaContenido(
            EstadoAgenda(
                cargando = false,
                fecha = hoy,
                agenda = AgendaDto(
                    hoy.toString(),
                    listOf(
                        CanchaAgendaDto(
                            1, "Cancha 1",
                            reservas = listOf(
                                ReservaAgendaDto(1, "10:00", "11:00", "POR_CERRAR", "EFECTIVO", "20.00", "Ana Mera", cobrable = true, inasistenciaMarcable = true),
                                ReservaAgendaDto(2, "18:00", "19:00", "EN_VERIFICACION", "TRANSFERENCIA", "25.00", "Luis Zambrano"),
                            ),
                            bloqueos = listOf(BloqueoAgendaDto(1, "14:00", "15:00", "Mantenimiento")),
                        ),
                        CanchaAgendaDto(2, "Cancha 2"),
                    ),
                ),
            ),
            AccionesAgenda(),
        )
    }
}
