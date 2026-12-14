package com.canchapp.movil.cliente.misreservas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.canchapp.movil.cliente.reservar.data.ReservaDetalleDto
import com.canchapp.movil.cliente.reservar.data.ReservasRepository
import com.canchapp.movil.cliente.reservar.data.SaldoDto
import com.canchapp.movil.core.red.MarcaDeCarga
import com.canchapp.movil.core.red.MensajeError
import com.canchapp.movil.core.red.ModoCarga
import com.canchapp.movil.core.red.aMensajeError
import com.canchapp.movil.core.tiemporeal.CambioEnVivo
import com.canchapp.movil.core.tiemporeal.CanalTiempoReal
import com.canchapp.movil.core.tiemporeal.SinTiempoReal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Las dos pestañas de «Mis reservas». */
enum class PestanaMisReservas { PROXIMAS, HISTORIAL, SALDO }

/** El saldo a favor y sus movimientos (RF-11, RF-12). */
data class EstadoSaldo(
    val cargando: Boolean = false,
    val error: MensajeError? = null,
    val saldo: SaldoDto? = null,
)

/**
 * Una lista que llega del backend.
 *
 * @param cargada ya se pidió al menos una vez (el historial se pide recién al abrir su pestaña)
 * @param pagina la última página recibida; solo el historial tiene más de una
 */
data class ListaReservas(
    val cargada: Boolean = false,
    val cargando: Boolean = false,
    val cargandoMas: Boolean = false,
    val error: MensajeError? = null,
    val reservas: List<ReservaDetalleDto> = emptyList(),
    val pagina: Int = 0,
    val hayMas: Boolean = false,
)

/** Estado de la pantalla 5 · Mis reservas (RF-14). */
data class EstadoMisReservas(
    val pestana: PestanaMisReservas = PestanaMisReservas.PROXIMAS,
    val proximas: ListaReservas = ListaReservas(),
    val historial: ListaReservas = ListaReservas(),
    val saldo: EstadoSaldo = EstadoSaldo(),
    /** Se está actualizando por el gesto de deslizar. */
    val refrescando: Boolean = false,
) {
    /** Alguna lista se está pidiendo. */
    val ocupada: Boolean
        get() = refrescando || proximas.cargando || historial.cargando || saldo.cargando
    val actual: ListaReservas
        get() = if (pestana == PestanaMisReservas.PROXIMAS) proximas else historial
}

/**
 * Pantalla 5 · Mis reservas (RF-14).
 *
 * «Próximas» trae las reservas vigentes; «Historial», las cerradas, por páginas. El backend decide en
 * qué lista va cada reserva y en qué orden: la app no clasifica estados ni fechas.
 */
@HiltViewModel
class MisReservasViewModel @Inject constructor(
    private val reservas: ReservasRepository,
    tiempoReal: CanalTiempoReal = SinTiempoReal,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoMisReservas())
    val estado: StateFlow<EstadoMisReservas> = _estado.asStateFlow()

    private val marca = MarcaDeCarga()

    init {
        recargarTodo(ModoCarga.COMPLETA)
        // RNF-14: el administrador aprobó, rechazó o cobró una reserva del cliente.
        viewModelScope.launch {
            tiempoReal.cambios.collect { cambio ->
                if (cambio is CambioEnVivo.Disponibilidad || _estado.value.ocupada) return@collect
                recargarTodo(ModoCarga.SILENCIOSA)
            }
        }
    }

    fun elegir(pestana: PestanaMisReservas) {
        _estado.update { it.copy(pestana = pestana) }
        if (pestana == PestanaMisReservas.HISTORIAL && !_estado.value.historial.cargada) cargarHistorial()
    }

    /** Vuelve a pedir las listas que ya se cargaron. */
    fun recargar() {
        recargarTodo(ModoCarga.COMPLETA)
    }

    /** Deslizar hacia abajo para actualizar. */
    fun refrescar() {
        if (_estado.value.refrescando) return
        _estado.update { it.copy(refrescando = true) }
        recargarTodo(ModoCarga.DESLIZAR)
    }

    /** Al volver a la pantalla (por ejemplo, después de pagar o cancelar): recarga sin mostrar nada. */
    fun alVolver() {
        if (_estado.value.ocupada || marca.reciente()) return
        recargarTodo(ModoCarga.SILENCIOSA)
    }

    /** Próximas, saldo y, si ya se abrió, el historial; al terminar las tres se apaga el indicador. */
    private fun recargarTodo(modo: ModoCarga) {
        viewModelScope.launch {
            listOfNotNull(
                cargarProximas(modo),
                cargarSaldo(modo),
                if (_estado.value.historial.cargada) cargarHistorial(modo) else null,
            ).joinAll()
            marca.marcar()
            _estado.update { it.copy(refrescando = false) }
        }
    }

    /** Si ya hay datos, una actualización fallida al volver no los tapa con un error. */
    private fun silenciar(modo: ModoCarga, hayDatos: Boolean) = modo == ModoCarga.SILENCIOSA && hayDatos

    /** Reintenta la pestaña que se está viendo. */
    fun reintentar() = when (_estado.value.pestana) {
        PestanaMisReservas.PROXIMAS -> cargarProximas()
        PestanaMisReservas.HISTORIAL -> cargarHistorial()
        PestanaMisReservas.SALDO -> cargarSaldo()
    }

    /** El saldo se muestra arriba y en su pestaña; cancelar una reserva pagada lo cambia (RF-12). */
    private fun cargarSaldo(modo: ModoCarga = ModoCarga.COMPLETA): Job {
        if (modo == ModoCarga.COMPLETA) {
            _estado.update { it.copy(saldo = it.saldo.copy(cargando = it.saldo.saldo == null, error = null)) }
        }
        return viewModelScope.launch {
            reservas.saldo()
                .onSuccess { s -> _estado.update { it.copy(saldo = EstadoSaldo(saldo = s)) } }
                .onFailure { falla ->
                    _estado.update {
                        if (silenciar(modo, it.saldo.saldo != null)) it
                        else it.copy(saldo = it.saldo.copy(cargando = false, error = falla.aMensajeError()))
                    }
                }
        }
    }

    /** Pide la página siguiente del historial. */
    fun cargarMas() {
        val historial = _estado.value.historial
        if (!historial.hayMas || historial.cargandoMas || historial.cargando) return
        _estado.update { it.copy(historial = it.historial.copy(cargandoMas = true, error = null)) }
        viewModelScope.launch {
            reservas.historial(historial.pagina + 1)
                .onSuccess { p ->
                    _estado.update { e ->
                        e.copy(historial = e.historial.copy(cargandoMas = false, reservas = e.historial.reservas + p.reservas,
                            pagina = p.pagina, hayMas = p.hayMas))
                    }
                }
                .onFailure { falla ->
                    _estado.update { it.copy(historial = it.historial.copy(cargandoMas = false, error = falla.aMensajeError())) }
                }
        }
    }

    private fun cargarProximas(modo: ModoCarga = ModoCarga.COMPLETA): Job {
        if (modo == ModoCarga.COMPLETA) {
            _estado.update { it.copy(proximas = it.proximas.copy(cargando = !it.proximas.cargada, error = null)) }
        }
        return viewModelScope.launch {
            reservas.proximas()
                .onSuccess { lista ->
                    _estado.update { it.copy(proximas = ListaReservas(cargada = true, reservas = lista)) }
                }
                .onFailure { falla ->
                    _estado.update {
                        if (silenciar(modo, it.proximas.cargada)) it
                        else it.copy(proximas = it.proximas.copy(cargando = false, error = falla.aMensajeError()))
                    }
                }
        }
    }

    /** Siempre desde la primera página: al recargar, el historial vuelve a empezar. */
    private fun cargarHistorial(modo: ModoCarga = ModoCarga.COMPLETA): Job {
        if (modo == ModoCarga.COMPLETA) {
            _estado.update { it.copy(historial = it.historial.copy(cargando = !it.historial.cargada, error = null)) }
        }
        return viewModelScope.launch {
            reservas.historial(0)
                .onSuccess { p ->
                    _estado.update {
                        it.copy(historial = ListaReservas(cargada = true, reservas = p.reservas, pagina = p.pagina, hayMas = p.hayMas))
                    }
                }
                .onFailure { falla ->
                    _estado.update {
                        if (silenciar(modo, it.historial.cargada)) it
                        else it.copy(historial = it.historial.copy(cargando = false, error = falla.aMensajeError()))
                    }
                }
        }
    }
}
