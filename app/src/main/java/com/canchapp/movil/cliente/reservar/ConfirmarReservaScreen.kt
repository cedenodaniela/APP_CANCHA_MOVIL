package com.canchapp.movil.cliente.reservar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.canchapp.movil.R
import com.canchapp.movil.cliente.reservar.data.CotizacionDto
import com.canchapp.movil.cliente.reservar.data.EstadosReserva
import com.canchapp.movil.cliente.reservar.data.MetodosPago
import com.canchapp.movil.cliente.reservar.data.OpcionPagoDto
import com.canchapp.movil.cliente.reservar.data.ReservaDto
import com.canchapp.movil.core.red.MensajeError
import com.canchapp.movil.ui.componentes.Aviso
import com.canchapp.movil.ui.componentes.TipoAviso
import com.canchapp.movil.ui.componentes.textoDe
import com.canchapp.movil.ui.theme.CanchAppTheme
import com.canchapp.movil.ui.theme.Naranja
import com.canchapp.movil.ui.theme.TextoSuave
import com.canchapp.movil.ui.theme.Verde
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.canchapp.movil.ui.theme.NegroAzulado

/** Etiquetas para las pruebas de pantalla. */
object EtiquetasConfirmacion {
    const val RESERVAR = "confirmar_reservar"
    const val OTRO_HORARIO = "confirmar_otro_horario"
    const val REINTENTAR = "confirmar_reintentar"
    const val PAGAR = "confirmar_pagar"
    const val LISTO = "confirmar_listo"
    fun metodo(metodo: String) = "confirmar_metodo_$metodo"
    const val USAR_SALDO = "confirmar_usar_saldo"
}

/** Lo que la persona puede hacer al confirmar. */
data class AccionesConfirmacion(
    val alVolver: () -> Unit = {},
    val alReservar: () -> Unit = {},
    val alReintentar: () -> Unit = {},
    /** Vuelve a la disponibilidad y la recarga: el horario cambió o la reserva ya se creó. */
    val alElegirOtroHorario: () -> Unit = {},
    /** Lleva a la pantalla 4 para pagar la reserva recién creada (RF-08). */
    val alPagar: (reservaId: Long) -> Unit = {},
    val alElegirMetodo: (String) -> Unit = {},
    val alAlternarSaldo: () -> Unit = {},
)

private val LOCALE_EC: Locale = Locale.forLanguageTag("es-EC")
private val ZONA: ZoneId = ZoneId.of("America/Guayaquil")
private val FORMATO_FECHA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", LOCALE_EC)
private val FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm", LOCALE_EC)

/**
 * Pantalla 3 · Confirmar la reserva (RF-07).
 *
 * Muestra lo que el backend cotizó (cancha, fecha, horario, forma de pago y total) y crea la
 * reserva con «Reservar». Si otro cliente se adelanta, el backend responde 409 y se ofrece volver a
 * elegir otro horario.
 */
@Composable
fun ConfirmarReservaScreen(
    canchaId: Long,
    fecha: String,
    bloques: List<String>,
    alVolver: () -> Unit,
    alElegirOtroHorario: () -> Unit,
    alPagar: (reservaId: Long) -> Unit,
    viewModel: ConfirmarReservaViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.iniciar(canchaId, fecha, bloques) }
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    ConfirmarReservaContenido(
        estado = estado,
        acciones = AccionesConfirmacion(
            alVolver = alVolver,
            alReservar = viewModel::reservar,
            alReintentar = viewModel::cotizar,
            alElegirOtroHorario = alElegirOtroHorario,
            alPagar = alPagar,
            alElegirMetodo = viewModel::elegirMetodo,
            alAlternarSaldo = viewModel::alternarSaldo,
        ),
    )
}

/** Confirmación sin estado propio: se prueba y se previsualiza con cualquier [EstadoConfirmacion]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmarReservaContenido(estado: EstadoConfirmacion, acciones: AccionesConfirmacion) {
    val creada = estado.creada
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (creada != null) R.string.titulo_reserva_creada else R.string.titulo_confirmar_reserva))
                },
                navigationIcon = {
                    // Con la reserva creada no se vuelve a la confirmación: se sigue al pago.
                    if (creada == null) {
                        IconButton(onClick = acciones.alVolver) {
                            Icon(painterResource(R.drawable.ic_atras), contentDescription = stringResource(R.string.accion_volver))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NegroAzulado,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { relleno ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val cotizacion = estado.cotizacion
                when {
                    creada != null && creada.estado == EstadosReserva.PAGADA ->
                        ReservaPagadaConSaldo(creada, acciones.alElegirOtroHorario)
                    creada != null && creada.estado == EstadosReserva.CONFIRMADA ->
                        ReservaConfirmada(creada, acciones.alElegirOtroHorario)
                    creada != null -> ReservaCreada(creada) { acciones.alPagar(creada.id) }
                    estado.cargando -> Cargando()
                    cotizacion == null -> SinCotizacion(estado, acciones)
                    else -> Confirmacion(cotizacion, estado, acciones)
                }
            }
        }
    }
}

@Composable
private fun Confirmacion(cotizacion: CotizacionDto, estado: EstadoConfirmacion, acciones: AccionesConfirmacion) {
    Detalle(
        cancha = cotizacion.cancha,
        fecha = cotizacion.fecha,
        inicio = cotizacion.inicio,
        fin = cotizacion.fin,
        total = cotizacion.total,
        metodo = if (estado.saldoCubreTodo) MetodosPago.SALDO_FAVOR else estado.metodo,
    )
    if (estado.haySaldo) UsarSaldo(cotizacion, estado, acciones.alAlternarSaldo)
    if (cotizacion.metodosPago.isNotEmpty() && !estado.saldoCubreTodo) {
        FormaDePago(cotizacion, estado, acciones)
    }
    val aPagar = if (estado.usarSaldo) cotizacion.montoConSaldo ?: cotizacion.total else cotizacion.total
    Text(
        if (estado.saldoCubreTodo) {
            stringResource(R.string.texto_saldo_cubre_todo)
        } else if (estado.metodo == MetodosPago.EFECTIVO) {
            stringResource(R.string.texto_pago_en_complejo, aPagar)
        } else {
            pluralStringResource(
                R.plurals.texto_plazo_comprobante,
                cotizacion.minutosParaComprobante,
                cotizacion.minutosParaComprobante,
            )
        },
        style = MaterialTheme.typography.bodyLarge,
    )
    estado.errorReserva?.let { Aviso(textoDe(it)) }
    if (estado.horarioPerdido) {
        BotonOtroHorario(acciones.alElegirOtroHorario)
    } else {
        Button(
            onClick = acciones.alReservar,
            enabled = !estado.reservando,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag(EtiquetasConfirmacion.RESERVAR),
        ) {
            if (estado.reservando) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text(stringResource(R.string.accion_reservar))
            }
        }
    }
}

/** Usar el saldo a favor (RF-11): cuánto se aplica y cuánto queda, como lo calcula el backend. */
@Composable
private fun UsarSaldo(cotizacion: CotizacionDto, estado: EstadoConfirmacion, alAlternar: () -> Unit) {
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = estado.usarSaldo, enabled = !estado.reservando, role = Role.Switch, onValueChange = { alAlternar() })
            .testTag(EtiquetasConfirmacion.USAR_SALDO),
    ) {
        Row(Modifier.padding(12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.texto_usar_saldo, cotizacion.saldoDisponible), style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold)
                if (estado.usarSaldo) {
                    Text(
                        stringResource(R.string.texto_saldo_aplicado, cotizacion.saldoAplicable, cotizacion.montoConSaldo ?: cotizacion.total),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextoSuave,
                    )
                }
            }
            Switch(checked = estado.usarSaldo, onCheckedChange = null)
        }
    }
}

/** El saldo cubrió todo: la reserva ya está pagada (RF-11). */
@Composable
private fun ReservaPagadaConSaldo(reserva: ReservaDto, alTerminar: () -> Unit) {
    Aviso(stringResource(R.string.texto_pagada_con_saldo), tipo = TipoAviso.EXITO)
    Detalle(
        cancha = reserva.cancha, fecha = reserva.fecha, inicio = reserva.inicio, fin = reserva.fin, total = reserva.total,
        metodo = reserva.metodoPago,
    )
    Text(stringResource(R.string.estado_pagada), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
        color = Verde)
    Button(
        onClick = alTerminar,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(EtiquetasConfirmacion.LISTO),
    ) { Text(stringResource(R.string.accion_listo)) }
}

/**
 * Transferencia o efectivo (RF-10). El backend dice cuáles puede usar este cliente; uno no disponible se
 * muestra apagado con su motivo (RN-07, RN-08), para que se entienda por qué.
 */
@Composable
private fun FormaDePago(cotizacion: CotizacionDto, estado: EstadoConfirmacion, acciones: AccionesConfirmacion) {
    Text(stringResource(R.string.titulo_forma_de_pago), style = MaterialTheme.typography.titleMedium)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        cotizacion.metodosPago.forEach { opcion ->
            val elegido = estado.metodo == opcion.metodo
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = elegido,
                        enabled = opcion.disponible && !estado.reservando,
                        role = Role.RadioButton,
                        onClick = { acciones.alElegirMetodo(opcion.metodo) },
                    )
                    .testTag(EtiquetasConfirmacion.metodo(opcion.metodo)),
            ) {
                Row(Modifier.padding(12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = elegido, onClick = null, enabled = opcion.disponible)
                    Spacer(Modifier.size(12.dp))
                    Column {
                        Text(
                            stringResource(nombreMetodo(opcion.metodo)),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (opcion.disponible) MaterialTheme.colorScheme.onSurface else TextoSuave,
                        )
                        opcion.motivo?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextoSuave) }
                    }
                }
            }
        }
    }
}

private fun nombreMetodo(metodo: String): Int = when (metodo) {
    MetodosPago.EFECTIVO -> R.string.pago_efectivo
    MetodosPago.SALDO_FAVOR -> R.string.pago_saldo
    else -> R.string.pago_transferencia
}

/** Reserva en efectivo: queda confirmada y se paga en el complejo (RF-10). */
@Composable
private fun ReservaConfirmada(reserva: ReservaDto, alTerminar: () -> Unit) {
    Aviso(stringResource(R.string.texto_reserva_confirmada), tipo = TipoAviso.EXITO)
    Detalle(
        cancha = reserva.cancha, fecha = reserva.fecha, inicio = reserva.inicio, fin = reserva.fin, total = reserva.total,
        metodo = reserva.metodoPago,
    )
    Text(
        stringResource(R.string.estado_confirmada),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = Verde,
    )
    Text(stringResource(R.string.texto_pago_en_complejo, reserva.montoAPagar ?: reserva.total), style = MaterialTheme.typography.bodyLarge)
    Button(
        onClick = alTerminar,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(EtiquetasConfirmacion.LISTO),
    ) { Text(stringResource(R.string.accion_listo)) }
}

@Composable
private fun SinCotizacion(estado: EstadoConfirmacion, acciones: AccionesConfirmacion) {
    estado.error?.let { Aviso(textoDe(it)) }
    if (estado.horarioPerdido || estado.error is MensajeError.DelServidor) {
        // El backend rechazó los bloques (ocupados, ya pasados, sin huecos…): reintentar no cambia nada.
        BotonOtroHorario(acciones.alElegirOtroHorario)
    } else {
        OutlinedButton(
            onClick = acciones.alReintentar,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(EtiquetasConfirmacion.REINTENTAR),
        ) { Text(stringResource(R.string.accion_reintentar)) }
    }
}

@Composable
private fun ReservaCreada(reserva: ReservaDto, alPagar: () -> Unit) {
    Aviso(stringResource(R.string.texto_reserva_creada), tipo = TipoAviso.EXITO)
    Detalle(
        cancha = reserva.cancha, fecha = reserva.fecha, inicio = reserva.inicio, fin = reserva.fin, total = reserva.total,
        metodo = reserva.metodoPago,
    )
    // El estado va con texto y con su color (pendiente = naranja).
    Text(
        stringResource(R.string.estado_pendiente_comprobante),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = Naranja,
    )
    reserva.venceComprobanteEn?.let { vence ->
        val hora = runCatching { Instant.parse(vence).atZone(ZONA).format(FORMATO_HORA) }.getOrNull()
        if (hora != null) {
            Text(stringResource(R.string.texto_vence_comprobante, hora), style = MaterialTheme.typography.bodyLarge)
        }
    }
    Button(
        onClick = alPagar,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(EtiquetasConfirmacion.PAGAR),
    ) { Text(stringResource(R.string.accion_pagar_transferencia)) }
}

@Composable
private fun Detalle(cancha: String, fecha: String, inicio: String, fin: String, total: String, metodo: String) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Fila(R.string.etiqueta_cancha, cancha)
            Fila(R.string.etiqueta_fecha, fechaLegible(fecha))
            Fila(R.string.etiqueta_horario, "$inicio – $fin")
            Fila(R.string.etiqueta_pago, stringResource(nombreMetodo(metodo)))
            HorizontalDivider()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.etiqueta_total), style = MaterialTheme.typography.titleMedium)
                Text("$$total", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun Fila(etiqueta: Int, valor: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(etiqueta), style = MaterialTheme.typography.bodyMedium, color = TextoSuave)
        Text(valor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BotonOtroHorario(alElegir: () -> Unit) {
    Button(
        onClick = alElegir,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(EtiquetasConfirmacion.OTRO_HORARIO),
    ) { Text(stringResource(R.string.accion_otro_horario)) }
}

@Composable
private fun Cargando() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { CircularProgressIndicator() }
}

/** «sábado 28 de noviembre». Si la fecha no se puede leer, se muestra como llegó. */
private fun fechaLegible(fecha: String): String =
    runCatching { LocalDate.parse(fecha).format(FORMATO_FECHA).replaceFirstChar { it.titlecase(LOCALE_EC) } }
        .getOrDefault(fecha)

@Preview(showSystemUi = true)
@Composable
private fun ConfirmarReservaPreview() {
    CanchAppTheme {
        ConfirmarReservaContenido(
            estado = EstadoConfirmacion(
                cargando = false,
                cotizacion = CotizacionDto(
                    1, "Cancha 1", "2026-11-28", "17:30", "18:30", "22.50", 15,
                    listOf(
                        OpcionPagoDto(MetodosPago.TRANSFERENCIA, true),
                        OpcionPagoDto(MetodosPago.EFECTIVO, false, "Ya tienes una reserva en efectivo por pagar."),
                    ),
                ),
            ),
            acciones = AccionesConfirmacion(),
        )
    }
}

@Preview(showSystemUi = true)
@Composable
private fun ReservaCreadaPreview() {
    CanchAppTheme {
        ConfirmarReservaContenido(
            estado = EstadoConfirmacion(
                cargando = false,
                creada = ReservaDto(9, 1, "Cancha 1", "2026-11-28", "17:30", "18:30", "PENDIENTE_COMPROBANTE",
                    "TRANSFERENCIA", "22.50", "2026-11-28T15:15:00Z"),
            ),
            acciones = AccionesConfirmacion(),
        )
    }
}
