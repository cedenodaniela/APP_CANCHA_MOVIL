package com.canchapp.movil.cliente.pago

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.canchapp.movil.cliente.reservar.data.CancelacionDto
import com.canchapp.movil.cliente.reservar.data.EstadosReserva
import com.canchapp.movil.cliente.reservar.data.ReservaDetalleDto
import com.canchapp.movil.cliente.reservar.data.ReservasRepository
import com.canchapp.movil.core.imagenes.PreparadorFoto
import com.canchapp.movil.core.red.MensajeError
import com.canchapp.movil.core.red.aMensajeError
import com.canchapp.movil.core.tiemporeal.CambioEnVivo
import com.canchapp.movil.core.tiemporeal.CanalTiempoReal
import com.canchapp.movil.core.tiemporeal.SinTiempoReal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Código con el que el backend avisa que el tiempo para el comprobante terminó (RN-05). */
const val CODIGO_PLAZO_VENCIDO = "PLAZO_VENCIDO"

/**
 * Estado de la pantalla 4 · Pago por transferencia (RF-08).
 *
 * @param foto el comprobante elegido en la cámara o la galería, todavía sin enviar
 * @param fotoIlegible la foto elegida no se pudo leer como imagen
 */
data class EstadoPago(
    val cargando: Boolean = true,
    val error: MensajeError? = null,
    val reserva: ReservaDetalleDto? = null,
    val foto: Uri? = null,
    val fotoIlegible: Boolean = false,
    val enviando: Boolean = false,
    val errorEnvio: MensajeError? = null,
    val cancelando: Boolean = false,
    val errorCancelacion: MensajeError? = null,
    /** La cancelación que se acaba de hacer, para el aviso con el saldo acreditado (RF-12). */
    val cancelacion: CancelacionDto? = null,
) {
    /** Solo una reserva que espera su comprobante acepta uno. */
    val puedeEnviar: Boolean
        get() = reserva?.estado == EstadosReserva.PENDIENTE_COMPROBANTE && foto != null && !enviando
}

/**
 * Pantalla 4 · Pago por transferencia (RF-08).
 *
 * Muestra los datos bancarios, el monto y la hora límite que manda el backend; prepara la foto del
 * comprobante y la envía. La reserva pasa a «En verificación» y espera al administrador (RF-09).
 * Si el plazo terminó, el backend la expira y la pantalla lo muestra.
 */
@HiltViewModel
class PagoViewModel @Inject constructor(
    private val reservas: ReservasRepository,
    private val preparador: PreparadorFoto,
    tiempoReal: CanalTiempoReal = SinTiempoReal,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoPago())
    val estado: StateFlow<EstadoPago> = _estado.asStateFlow()

    private var reservaId: Long? = null

    init {
        // RNF-14: el administrador aprobó o rechazó el comprobante, o la reserva expiró: se ve al instante.
        viewModelScope.launch {
            tiempoReal.cambios.collect { cambio ->
                val esta = cambio is CambioEnVivo.Reserva && cambio.reservaId == reservaId
                if (esta || cambio == CambioEnVivo.Reconectado) cargar()
            }
        }
    }

    /** Solo actúa la primera vez: al girar la pantalla no se vuelve a consultar. */
    fun iniciar(id: Long) {
        if (reservaId != null) return
        reservaId = id
        cargar()
    }

    /**
     * Vuelve a pedir la reserva. La pantalla lo llama también cuando el contador llega a cero: el
     * backend decide si expiró.
     */
    fun cargar() {
        val id = reservaId ?: return
        _estado.update { it.copy(cargando = it.reserva == null, error = null) }
        viewModelScope.launch {
            reservas.detalle(id)
                .onSuccess { r -> _estado.update { it.copy(cargando = false, reserva = r) } }
                .onFailure { falla -> _estado.update { it.copy(cargando = false, error = falla.aMensajeError()) } }
        }
    }

    /**
     * Cancela la reserva (RF-12). El plazo, el monto y si se puede los decide el backend; con el
     * comprobante en verificación responde con su mensaje y avisa al administrador (RN-11).
     */
    fun cancelar() {
        val id = reservaId ?: return
        if (_estado.value.cancelando) return
        _estado.update { it.copy(cancelando = true, errorCancelacion = null) }
        viewModelScope.launch {
            reservas.cancelar(id)
                .onSuccess { c ->
                    _estado.update { it.copy(cancelando = false, cancelacion = c) }
                    cargar()
                }
                .onFailure { falla -> _estado.update { it.copy(cancelando = false, errorCancelacion = falla.aMensajeError()) } }
        }
    }

    fun elegirFoto(uri: Uri) = _estado.update { it.copy(foto = uri, fotoIlegible = false, errorEnvio = null) }

    fun enviar() {
        val id = reservaId ?: return
        val foto = _estado.value.foto ?: return
        if (!_estado.value.puedeEnviar) return
        _estado.update { it.copy(enviando = true, errorEnvio = null, fotoIlegible = false) }
        viewModelScope.launch {
            val jpg = preparador.preparar(foto)
            if (jpg == null) {
                _estado.update { it.copy(enviando = false, fotoIlegible = true) }
                return@launch
            }
            reservas.subirComprobante(id, jpg)
                .onSuccess { subido ->
                    _estado.update { e ->
                        e.copy(enviando = false, foto = null, reserva = e.reserva?.copy(estado = subido.estado))
                    }
                }
                .onFailure { falla ->
                    val mensaje = falla.aMensajeError()
                    _estado.update { it.copy(enviando = false, errorEnvio = mensaje) }
                    // El backend ya expiró la reserva: se recarga para mostrar su estado real.
                    if ((mensaje as? MensajeError.DelServidor)?.codigo == CODIGO_PLAZO_VENCIDO) cargar()
                }
        }
    }
}
