package com.canchapp.movil.admin.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.canchapp.movil.admin.agenda.data.AgendaDto
import com.canchapp.movil.admin.agenda.data.AgendaRepository
import com.canchapp.movil.admin.agenda.data.ReservaAgendaDto
import com.canchapp.movil.core.red.MarcaDeCarga
import com.canchapp.movil.core.red.MensajeError
import com.canchapp.movil.core.red.ModoCarga
import com.canchapp.movil.core.red.aMensajeError
import com.canchapp.movil.core.tiemporeal.CambioEnVivo
import com.canchapp.movil.core.tiemporeal.CanalTiempoReal
import com.canchapp.movil.core.tiemporeal.SinTiempoReal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Estado de la pantalla 7 · Agenda del día (RF-15).
 *
 * @param fecha la que se está viendo; `null` hasta que el backend responda con «hoy»
 * @param seleccionada la reserva abierta en detalle
 */
data class EstadoAgenda(
    val cargando: Boolean = true,
    val error: MensajeError? = null,
    val fecha: LocalDate? = null,
    val agenda: AgendaDto? = null,
    val seleccionada: ReservaAgendaDto? = null,
    /** Se está registrando el pago o la inasistencia de la reserva abierta (RF-10). */
    val cobrando: Boolean = false,
    val errorCobro: MensajeError? = null,
    /** Lo último que se registró, para el aviso de éxito. */
    val ultimoCobro: Cobro? = null,
    /** Se está actualizando por el gesto de deslizar. */
    val refrescando: Boolean = false,
)

/** Lo que el administrador registró de una reserva en efectivo (RF-10). */
enum class Cobro { PAGO, INASISTENCIA }

/**
 * Pantalla 7 · Agenda del día del administrador (RF-15).
 *
 * Pide al backend la agenda de una fecha y deja pasar al día anterior o al siguiente. «Hoy» lo decide el
 * backend, en la zona del complejo.
 */
@HiltViewModel
class AgendaViewModel @Inject constructor(
    private val agenda: AgendaRepository,
    tiempoReal: CanalTiempoReal = SinTiempoReal,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoAgenda())
    val estado: StateFlow<EstadoAgenda> = _estado.asStateFlow()

    /** Si se cambia de día antes de que responda, la consulta anterior se cancela. */
    private var consulta: Job? = null
    private val marca = MarcaDeCarga()

    init {
        consultar(null)
        // RNF-14: una reserva, un pago o un bloqueo de este día aparece sin actualizar a mano. Todo cambio
        // de reserva llega también como cambio de disponibilidad, así que basta con escuchar ese.
        viewModelScope.launch {
            tiempoReal.cambios.collect { cambio ->
                val e = _estado.value
                if (e.cargando || e.refrescando || e.cobrando || e.fecha == null) return@collect
                val esteDia = cambio is CambioEnVivo.Disponibilidad && cambio.fecha == e.fecha
                if (esteDia || cambio == CambioEnVivo.Reconectado) consultar(e.fecha, ModoCarga.SILENCIOSA)
            }
        }
    }

    fun recargar() = consultar(_estado.value.fecha)

    /** Deslizar hacia abajo para actualizar. */
    fun refrescar() = consultar(_estado.value.fecha, ModoCarga.DESLIZAR)

    /** Al volver a la pantalla: recarga sin mostrar nada, salvo que esté cargando o acabe de cargar. */
    fun alVolver() {
        val e = _estado.value
        if (e.cargando || e.refrescando || e.cobrando || marca.reciente()) return
        consultar(e.fecha, ModoCarga.SILENCIOSA)
    }

    fun hoy() = consultar(null)

    fun diaAnterior() = _estado.value.fecha?.let { consultar(it.minusDays(1)) }

    fun diaSiguiente() = _estado.value.fecha?.let { consultar(it.plusDays(1)) }

    fun abrir(reserva: ReservaAgendaDto) = _estado.update { it.copy(seleccionada = reserva, errorCobro = null, ultimoCobro = null) }

    fun cerrar() = _estado.update { it.copy(seleccionada = null, errorCobro = null) }

    /** El cliente pagó en el complejo (RF-10). La regla de qué se puede cobrar la valida el backend. */
    fun registrarPago() = cobrar(Cobro.PAGO) { id -> agenda.registrarPago(id) }

    /** El cliente no llegó (RN-08). */
    fun marcarInasistencia() = cobrar(Cobro.INASISTENCIA) { id -> agenda.marcarInasistencia(id) }

    private fun cobrar(cobro: Cobro, accion: suspend (Long) -> Result<*>) {
        val reserva = _estado.value.seleccionada ?: return
        if (_estado.value.cobrando) return
        _estado.update { it.copy(cobrando = true, errorCobro = null) }
        viewModelScope.launch {
            accion(reserva.id)
                .onSuccess {
                    _estado.update { it.copy(cobrando = false, seleccionada = null, ultimoCobro = cobro) }
                    recargar()
                }
                .onFailure { falla -> _estado.update { it.copy(cobrando = false, errorCobro = falla.aMensajeError()) } }
        }
    }

    /**
     * Cambiar de día cierra el detalle abierto; actualizar el mismo día ([ModoCarga.DESLIZAR] o
     * [ModoCarga.SILENCIOSA]) lo deja como está.
     */
    private fun consultar(fecha: LocalDate?, modo: ModoCarga = ModoCarga.COMPLETA) {
        consulta?.cancel()
        _estado.update {
            when (modo) {
                ModoCarga.COMPLETA ->
                    it.copy(cargando = true, refrescando = false, error = null, fecha = fecha ?: it.fecha, seleccionada = null, errorCobro = null)
                ModoCarga.DESLIZAR -> it.copy(refrescando = true)
                ModoCarga.SILENCIOSA -> it
            }
        }
        consulta = viewModelScope.launch {
            agenda.agenda(fecha)
                .onSuccess { a ->
                    marca.marcar()
                    _estado.update { it.copy(cargando = false, refrescando = false, error = null, agenda = a, fecha = LocalDate.parse(a.fecha)) }
                }
                .onFailure { falla ->
                    _estado.update {
                        if (modo == ModoCarga.COMPLETA || it.agenda == null) {
                            it.copy(cargando = false, refrescando = false, error = falla.aMensajeError())
                        } else {
                            it.copy(refrescando = false)
                        }
                    }
                }
        }
    }
}
