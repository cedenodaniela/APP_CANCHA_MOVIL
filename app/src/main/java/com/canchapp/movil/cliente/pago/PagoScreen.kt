package com.canchapp.movil.cliente.pago

import com.canchapp.movil.core.red.RelojServidor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.canchapp.movil.R
import com.canchapp.movil.cliente.reservar.data.DatosBancariosDto
import com.canchapp.movil.cliente.reservar.data.EstadosReserva
import com.canchapp.movil.cliente.reservar.data.ReservaDetalleDto
import com.canchapp.movil.ui.componentes.Aviso
import com.canchapp.movil.ui.componentes.TipoAviso
import com.canchapp.movil.ui.componentes.rememberSelectorFoto
import com.canchapp.movil.ui.componentes.textoDe
import com.canchapp.movil.ui.theme.Violeta
import com.canchapp.movil.ui.theme.CanchAppTheme
import com.canchapp.movil.ui.theme.Naranja
import com.canchapp.movil.ui.theme.Rojo
import com.canchapp.movil.ui.theme.TextoSuave
import com.canchapp.movil.ui.theme.Verde
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.canchapp.movil.ui.theme.NegroAzulado

/** Etiquetas para las pruebas de pantalla. */
object EtiquetasPago {
    const val CONTADOR = "pago_contador"
    const val CAMARA = "pago_camara"
    const val GALERIA = "pago_galeria"
    const val ENVIAR = "pago_enviar"
    const val LISTO = "pago_listo"
    const val OTRO_HORARIO = "pago_otro_horario"
    const val REINTENTAR = "pago_reintentar"
    const val CANCELAR = "pago_cancelar"
    const val CONFIRMAR_CANCELAR = "pago_confirmar_cancelar"
}

/** Lo que la persona puede hacer al pagar. */
data class AccionesPago(
    val alVolver: () -> Unit = {},
    val alTomarFoto: () -> Unit = {},
    val alElegirGaleria: () -> Unit = {},
    val alEnviar: () -> Unit = {},
    val alRecargar: () -> Unit = {},
    val alCancelar: () -> Unit = {},
    /** Vuelve a la disponibilidad: el pago terminó o la reserva expiró. */
    val alTerminar: () -> Unit = {},
)

private val ZONA: ZoneId = ZoneId.of("America/Guayaquil")
private val FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm")

/**
 * Pantalla 4 · Pago por transferencia (RF-08).
 *
 * Datos bancarios, monto y un contador hasta la hora límite que manda el backend (RN-05). El cliente
 * toma o elige la foto del comprobante y la envía; la reserva queda «En verificación».
 */
@Composable
fun PagoScreen(
    reservaId: Long,
    alVolver: () -> Unit,
    alTerminar: () -> Unit,
    viewModel: PagoViewModel = hiltViewModel(),
) {
    LaunchedEffect(reservaId) { viewModel.iniciar(reservaId) }
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val selector = rememberSelectorFoto("comprobante", viewModel::elegirFoto)
    PagoContenido(
        estado = estado,
        acciones = AccionesPago(
            alVolver = alVolver,
            alTomarFoto = selector.tomarFoto,
            alElegirGaleria = selector.elegirDeGaleria,
            alEnviar = viewModel::enviar,
            alRecargar = viewModel::cargar,
            alCancelar = viewModel::cancelar,
            alTerminar = alTerminar,
        ),
    )
}

/** Pago sin estado propio: se prueba y se previsualiza con cualquier [EstadoPago]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PagoContenido(estado: EstadoPago, acciones: AccionesPago) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.titulo_pago)) },
                navigationIcon = {
                    IconButton(onClick = acciones.alVolver) {
                        Icon(painterResource(R.drawable.ic_atras), contentDescription = stringResource(R.string.accion_volver))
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
                val reserva = estado.reserva
                when {
                    estado.cargando -> Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { CircularProgressIndicator() }
                    reserva == null -> {
                        estado.error?.let { Aviso(textoDe(it)) }
                        OutlinedButton(
                            onClick = acciones.alRecargar,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag(EtiquetasPago.REINTENTAR),
                        ) { Text(stringResource(R.string.accion_reintentar)) }
                    }
                    reserva.estado == EstadosReserva.PENDIENTE_COMPROBANTE -> Pendiente(reserva, estado, acciones)
                    reserva.estado == EstadosReserva.EN_VERIFICACION -> Enviado(reserva, acciones.alTerminar)
                    reserva.estado == EstadosReserva.EXPIRADA -> Expirada(acciones.alTerminar)
                    reserva.estado == EstadosReserva.PAGADA -> Pagada(reserva, acciones.alTerminar)
                    reserva.estado == EstadosReserva.CONFIRMADA -> Confirmada(reserva, acciones.alTerminar)
                    reserva.estado == EstadosReserva.RECHAZADA -> Rechazada(reserva, acciones.alTerminar)
                    else -> OtroEstado(reserva, acciones.alTerminar)
                }
                if (reserva != null && !estado.cargando) {
                    SeccionCancelar(reserva, estado, acciones.alCancelar)
                }
            }
        }
    }
}

@Composable
private fun Pendiente(reserva: ReservaDetalleDto, estado: EstadoPago, acciones: AccionesPago) {
    reserva.venceComprobanteEn?.let { Contador(it, acciones.alRecargar) }
    DatosTransferencia(reserva.datosBancarios, reserva.montoAPagar ?: reserva.total, reserva.saldoAplicado)
    Text(
        "${reserva.cancha} · ${reserva.inicio} – ${reserva.fin}",
        style = MaterialTheme.typography.bodyMedium,
        color = TextoSuave,
    )

    Text(stringResource(R.string.seccion_comprobante), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    estado.foto?.let { foto ->
        AsyncImage(
            model = foto,
            contentDescription = stringResource(R.string.descripcion_comprobante),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
    } ?: Text(stringResource(R.string.ayuda_comprobante), style = MaterialTheme.typography.bodyMedium)

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = acciones.alTomarFoto,
            enabled = !estado.enviando,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag(EtiquetasPago.CAMARA),
        ) {
            Icon(painterResource(R.drawable.ic_camara), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.accion_tomar_foto))
        }
        OutlinedButton(
            onClick = acciones.alElegirGaleria,
            enabled = !estado.enviando,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag(EtiquetasPago.GALERIA),
        ) {
            Icon(painterResource(R.drawable.ic_galeria), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.accion_elegir_galeria))
        }
    }

    if (estado.fotoIlegible) Aviso(stringResource(R.string.foto_ilegible))
    estado.errorEnvio?.let { Aviso(textoDe(it)) }

    Button(
        onClick = acciones.alEnviar,
        enabled = estado.puedeEnviar,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(EtiquetasPago.ENVIAR),
    ) {
        if (estado.enviando) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        } else {
            Text(stringResource(R.string.accion_enviar_comprobante))
        }
    }
}

/**
 * Tiempo que falta para la hora límite del backend. La app no calcula el plazo: solo resta la hora
 * actual a esa hora, y la hora actual es la del backend ([RelojServidor]), no la del celular. Al llegar a
 * cero vuelve a preguntar al backend, que expira la reserva (RN-05).
 */
@Composable
private fun Contador(venceEn: String, alTerminar: () -> Unit) {
    val limite = remember(venceEn) { runCatching { Instant.parse(venceEn) }.getOrNull() } ?: return
    val restante by produceState(Duration.between(RelojServidor.ahora(), limite), limite) {
        while (true) {
            value = Duration.between(RelojServidor.ahora(), limite)
            if (value.isNegative || value.isZero) break
            delay(1_000)
        }
    }
    val terminado = restante.isNegative || restante.isZero
    LaunchedEffect(terminado) { if (terminado) alTerminar() }

    Surface(
        color = Naranja,
        contentColor = Color.White,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(EtiquetasPago.CONTADOR),
    ) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.estado_pendiente_comprobante), style = MaterialTheme.typography.labelLarge)
            Text(
                tiempoRestante(restante),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                // Los lectores de pantalla anuncian el tiempo sin interrumpir cada segundo.
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(
                stringResource(R.string.texto_vence_comprobante, limite.atZone(ZONA).format(FORMATO_HORA)),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** «14:32» si falta menos de una hora; «1:05:20» si falta más. Nunca negativo. */
internal fun tiempoRestante(restante: Duration): String {
    val segundos = maxOf(0L, restante.seconds)
    val horas = segundos / 3600
    val minutos = (segundos % 3600) / 60
    val resto = segundos % 60
    return if (horas > 0) "%d:%02d:%02d".format(horas, minutos, resto) else "%02d:%02d".format(minutos, resto)
}

@Composable
private fun DatosTransferencia(datos: DatosBancariosDto, total: String, saldoAplicado: String = "0.00") {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.titulo_datos_transferencia), style = MaterialTheme.typography.titleMedium)
            Fila(R.string.campo_banco, datos.banco)
            Fila(
                R.string.campo_tipo_cuenta,
                stringResource(if (datos.tipoCuenta == "CORRIENTE") R.string.tipo_cuenta_corriente else R.string.tipo_cuenta_ahorros),
            )
            Fila(R.string.campo_numero_cuenta, datos.numeroCuenta)
            Fila(R.string.campo_titular, datos.titular)
            HorizontalDivider()
            if ((saldoAplicado.toBigDecimalOrNull()?.signum() ?: 0) > 0) {
                Fila(R.string.etiqueta_saldo_aplicado, "−$$saldoAplicado")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.etiqueta_monto), style = MaterialTheme.typography.titleMedium)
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
        Spacer(Modifier.size(12.dp))
        Text(valor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Enviado(reserva: ReservaDetalleDto, alTerminar: () -> Unit) {
    Aviso(stringResource(R.string.texto_comprobante_recibido), tipo = TipoAviso.EXITO)
    Text(
        stringResource(R.string.estado_en_verificacion),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = Violeta,
    )
    Text("${reserva.cancha} · ${reserva.inicio} – ${reserva.fin} · $${reserva.total}", style = MaterialTheme.typography.bodyLarge)
    BotonFinal(R.string.accion_listo, EtiquetasPago.LISTO, alTerminar)
}

@Composable
private fun Expirada(alTerminar: () -> Unit) {
    Aviso(stringResource(R.string.texto_reserva_expirada))
    Text(
        stringResource(R.string.estado_expirada),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = Rojo,
    )
    BotonFinal(R.string.accion_otro_horario, EtiquetasPago.OTRO_HORARIO, alTerminar)
}

/**
 * Cancelar la reserva (RF-12). Aparece si el backend dice que es cancelable, y también con el
 * comprobante en verificación: ahí el intento no cancela, pero avisa al administrador (RN-11).
 */
@Composable
private fun SeccionCancelar(reserva: ReservaDetalleDto, estado: EstadoPago, alCancelar: () -> Unit) {
    var confirmando by rememberSaveable(reserva.id) { mutableStateOf(false) }
    estado.cancelacion?.let { c ->
        Aviso(
            if (c.saldoAcreditado.toBigDecimalOrNull()?.signum() == 1) {
                stringResource(R.string.texto_cancelada_con_saldo, c.saldoAcreditado, c.saldo)
            } else {
                stringResource(R.string.texto_cancelada_sin_saldo)
            },
            tipo = TipoAviso.EXITO,
        )
    }
    estado.errorCancelacion?.let { Aviso(textoDe(it)) }
    val enVerificacion = reserva.estado == EstadosReserva.EN_VERIFICACION
    if (!reserva.cancelable && !enVerificacion) return

    reserva.cancelableHasta?.let { hasta ->
        val hora = runCatching { Instant.parse(hasta).atZone(ZONA).format(FORMATO_HORA) }.getOrNull()
        if (hora != null) {
            Text(stringResource(R.string.texto_cancelable_hasta, hora), style = MaterialTheme.typography.bodyMedium, color = TextoSuave)
        }
    }
    OutlinedButton(
        onClick = { confirmando = true },
        enabled = !estado.cancelando,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Rojo),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(EtiquetasPago.CANCELAR),
    ) { Text(stringResource(R.string.accion_cancelar_reserva)) }

    if (confirmando) {
        val saldo = reserva.saldoAlCancelar
        AlertDialog(
            onDismissRequest = { confirmando = false },
            title = { Text(stringResource(R.string.titulo_cancelar_reserva)) },
            text = {
                Text(
                    when {
                        enVerificacion -> stringResource(R.string.texto_cancelar_en_verificacion)
                        saldo != null && saldo.toBigDecimalOrNull()?.signum() == 1 ->
                            stringResource(R.string.texto_cancelar_con_saldo, saldo)
                        else -> stringResource(R.string.texto_cancelar_sin_saldo)
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmando = false
                        alCancelar()
                    },
                    modifier = Modifier.testTag(EtiquetasPago.CONFIRMAR_CANCELAR),
                ) { Text(stringResource(R.string.accion_si_cancelar), color = Rojo) }
            },
            dismissButton = { TextButton(onClick = { confirmando = false }) { Text(stringResource(R.string.accion_no)) } },
        )
    }
}

/** Reserva en efectivo (RF-10): confirmada, se paga en el complejo. */
@Composable
private fun Confirmada(reserva: ReservaDetalleDto, alTerminar: () -> Unit) {
    Text(
        stringResource(R.string.estado_confirmada),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = Verde,
    )
    Text("${reserva.cancha} · ${reserva.inicio} – ${reserva.fin}", style = MaterialTheme.typography.bodyLarge)
    Text(stringResource(R.string.texto_pago_en_complejo, reserva.montoAPagar ?: reserva.total), style = MaterialTheme.typography.bodyLarge)
    BotonFinal(R.string.accion_listo, EtiquetasPago.LISTO, alTerminar)
}

/** El administrador aprobó el comprobante (RF-09): la reserva está pagada. */
@Composable
private fun Pagada(reserva: ReservaDetalleDto, alTerminar: () -> Unit) {
    Aviso(stringResource(R.string.texto_pago_aprobado), tipo = TipoAviso.EXITO)
    Text(
        stringResource(R.string.estado_pagada),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = Verde,
    )
    Text("${reserva.cancha} · ${reserva.inicio} – ${reserva.fin} · $${reserva.total}", style = MaterialTheme.typography.bodyLarge)
    BotonFinal(R.string.accion_listo, EtiquetasPago.LISTO, alTerminar)
}

/** El administrador rechazó el comprobante (RN-06): se muestra su motivo y el horario quedó libre. */
@Composable
private fun Rechazada(reserva: ReservaDetalleDto, alTerminar: () -> Unit) {
    Aviso(stringResource(R.string.texto_comprobante_rechazado, reserva.motivoRechazo.orEmpty()))
    Text(
        stringResource(R.string.estado_rechazada),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = Rojo,
    )
    BotonFinal(R.string.accion_otro_horario, EtiquetasPago.OTRO_HORARIO, alTerminar)
}

@Composable
private fun OtroEstado(reserva: ReservaDetalleDto, alTerminar: () -> Unit) {
    Text("${reserva.cancha} · ${reserva.inicio} – ${reserva.fin}", style = MaterialTheme.typography.bodyLarge)
    BotonFinal(R.string.accion_listo, EtiquetasPago.LISTO, alTerminar)
}

@Composable
private fun BotonFinal(texto: Int, etiqueta: String, alTocar: () -> Unit) {
    Button(
        onClick = alTocar,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(etiqueta),
    ) { Text(stringResource(texto)) }
}

private val RESERVA_PREVIA = ReservaDetalleDto(
    id = 9, canchaId = 1, cancha = "Cancha 1", fecha = "2026-11-29", inicio = "18:00", fin = "19:00",
    estado = EstadosReserva.PENDIENTE_COMPROBANTE, metodoPago = "TRANSFERENCIA", total = "25.00",
    venceComprobanteEn = "2099-01-01T00:00:00Z",
    datosBancarios = DatosBancariosDto("Banco Pichincha", "AHORROS", "2201234567", "Complejo Deportivo Calceta"),
)

@Preview(showSystemUi = true)
@Composable
private fun PagoPreview() {
    CanchAppTheme { PagoContenido(EstadoPago(cargando = false, reserva = RESERVA_PREVIA), AccionesPago()) }
}

@Preview(showSystemUi = true)
@Composable
private fun PagoEnviadoPreview() {
    CanchAppTheme {
        PagoContenido(
            EstadoPago(cargando = false, reserva = RESERVA_PREVIA.copy(estado = EstadosReserva.EN_VERIFICACION)),
            AccionesPago(),
        )
    }
}
