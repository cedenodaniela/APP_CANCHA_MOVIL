package com.canchapp.movil.cliente.reservar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.canchapp.movil.cliente.reservar.data.CotizacionDto
import com.canchapp.movil.cliente.reservar.data.MetodosPago
import com.canchapp.movil.cliente.reservar.data.ReservaDto
import com.canchapp.movil.cliente.reservar.data.ReservasRepository
import com.canchapp.movil.cliente.reservar.data.SolicitudReservaDto
import com.canchapp.movil.core.red.MensajeError
import com.canchapp.movil.core.red.aMensajeError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Código con el que el backend responde cuando otro cliente ya tomó el horario (RN-04). */
const val CODIGO_HORARIO_OCUPADO = "HORARIO_OCUPADO"

/** Estado de la pantalla 3 · Confirmar la reserva (RF-07). */
data class EstadoConfirmacion(
    val cargando: Boolean = true,
    val cotizacion: CotizacionDto? = null,
    /** La cotización falló: no hay nada que confirmar. */
    val error: MensajeError? = null,
    val reservando: Boolean = false,
    /** «Reservar» falló, por ejemplo porque otro cliente tomó el horario. */
    val errorReserva: MensajeError? = null,
    val creada: ReservaDto? = null,
    /** El método elegido: transferencia hasta que la persona elija otro disponible (RF-10). */
    val metodo: String = MetodosPago.TRANSFERENCIA,
    /** La persona eligió usar su saldo a favor (RF-11). */
    val usarSaldo: Boolean = false,
) {
    /** Hay saldo para aplicar en esta reserva: el backend lo dice en la cotización. */
    val haySaldo: Boolean
        get() = (cotizacion?.saldoAplicable?.toBigDecimalOrNull()?.signum() ?: 0) > 0

    /** Con el saldo elegido no queda nada por pagar: la reserva nacerá pagada (lo calcula el backend). */
    val saldoCubreTodo: Boolean
        get() = usarSaldo && cotizacion?.montoConSaldo?.toBigDecimalOrNull()?.signum() == 0

    /** El horario ya no se puede reservar: lo que queda es volver y elegir otro. */
    val horarioPerdido: Boolean
        get() = listOf(error, errorReserva).any { (it as? MensajeError.DelServidor)?.codigo == CODIGO_HORARIO_OCUPADO }
}

/**
 * Pantalla 3 · Confirmar la reserva (RF-07).
 *
 * Al entrar pide al backend la cotización (cancha, horario, total y minutos para el comprobante) y la
 * muestra tal cual; «Reservar» crea la reserva. La app no suma precios ni valida los bloques.
 */
@HiltViewModel
class ConfirmarReservaViewModel @Inject constructor(
    private val reservas: ReservasRepository,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoConfirmacion())
    val estado: StateFlow<EstadoConfirmacion> = _estado.asStateFlow()

    private var solicitud: SolicitudReservaDto? = null

    /** Solo actúa la primera vez: al girar la pantalla no se vuelve a cotizar. */
    fun iniciar(canchaId: Long, fecha: String, bloques: List<String>) {
        if (solicitud != null) return
        solicitud = SolicitudReservaDto(canchaId, fecha, bloques)
        cotizar()
    }

    fun cotizar() {
        val pedido = solicitud ?: return
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            reservas.cotizar(pedido)
                .onSuccess { c -> _estado.update { it.copy(cargando = false, cotizacion = c) } }
                .onFailure { falla -> _estado.update { it.copy(cargando = false, error = falla.aMensajeError()) } }
        }
    }

    /** Activa o desactiva el uso del saldo a favor (RF-11). */
    fun alternarSaldo() {
        if (_estado.value.haySaldo && !_estado.value.reservando) _estado.update { it.copy(usarSaldo = !it.usarSaldo) }
    }

    /** Elige el método de pago. Uno que el backend marcó como no disponible no se puede elegir. */
    fun elegirMetodo(metodo: String) {
        val opcion = _estado.value.cotizacion?.metodosPago?.firstOrNull { it.metodo == metodo } ?: return
        if (opcion.disponible) _estado.update { it.copy(metodo = metodo, errorReserva = null) }
    }

    fun reservar() {
        val pedido = solicitud?.copy(metodoPago = _estado.value.metodo, usarSaldo = true.takeIf { _estado.value.usarSaldo })
            ?: return
        if (_estado.value.reservando || _estado.value.creada != null) return
        _estado.update { it.copy(reservando = true, errorReserva = null) }
        viewModelScope.launch {
            reservas.reservar(pedido)
                .onSuccess { r -> _estado.update { it.copy(reservando = false, creada = r) } }
                .onFailure { falla -> _estado.update { it.copy(reservando = false, errorReserva = falla.aMensajeError()) } }
        }
    }
}
