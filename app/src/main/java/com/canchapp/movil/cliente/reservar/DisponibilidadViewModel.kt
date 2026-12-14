package com.canchapp.movil.cliente.reservar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.canchapp.movil.cliente.reservar.data.CanchaDisponibleDto
import com.canchapp.movil.cliente.reservar.data.DisponibilidadRepository
import com.canchapp.movil.cliente.reservar.data.ReservaDetalleDto
import com.canchapp.movil.cliente.reservar.data.ReservasRepository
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

/** Estado de la pantalla de disponibilidad del cliente (RF-06). */
data class EstadoDisponibilidad(
    val cargando: Boolean = true,
    val error: MensajeError? = null,
    val fecha: LocalDate? = null,
    val fechasPermitidas: List<LocalDate> = emptyList(),
    val canchas: List<CanchaDisponibleDto> = emptyList(),
    val canchaId: Long? = null,
    /** Inicio («18:00») de los bloques que la persona marcó. RF-07 los enviará al reservar. */
    val seleccionados: Set<String> = emptySet(),
    /** Reservas del cliente que esperan su comprobante, para volver a pagarlas (RF-08). */
    val enCurso: List<ReservaDetalleDto> = emptyList(),
    /** Se está actualizando por el gesto de deslizar. */
    val refrescando: Boolean = false,
) {
    /** La cancha que se está viendo: la elegida o, si ya no está, la primera. */
    val cancha: CanchaDisponibleDto?
        get() = canchas.firstOrNull { it.id == canchaId } ?: canchas.firstOrNull()
}

/**
 * Pantalla 2 · Disponibilidad (RF-06).
 *
 * Una sola consulta trae las fechas permitidas, las canchas activas y sus bloques. Cambiar de cancha
 * no vuelve a consultar: solo cambia lo que se muestra. La app no calcula nada.
 */
@HiltViewModel
class DisponibilidadViewModel @Inject constructor(
    private val disponibilidad: DisponibilidadRepository,
    private val reservas: ReservasRepository,
    tiempoReal: CanalTiempoReal = SinTiempoReal,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoDisponibilidad())
    val estado: StateFlow<EstadoDisponibilidad> = _estado.asStateFlow()

    /** La consulta en curso: si la persona cambia de fecha antes de que responda, se cancela. */
    private var consulta: Job? = null
    private val marca = MarcaDeCarga()

    init {
        consultar(null)
        cargarEnCurso()
        // RNF-14: si otra persona toma o libera un bloque de este día, la grilla se actualiza sola.
        viewModelScope.launch {
            tiempoReal.cambios.collect { cambio ->
                val e = _estado.value
                val esteDia = cambio is CambioEnVivo.Disponibilidad && cambio.fecha == e.fecha
                if (e.cargando || e.refrescando || e.fecha == null) return@collect
                if (esteDia || cambio == CambioEnVivo.Reconectado) consultar(e.fecha, ModoCarga.SILENCIOSA)
                if (cambio is CambioEnVivo.Reserva || cambio == CambioEnVivo.Reconectado) cargarEnCurso()
            }
        }
    }

    /** Vuelve a consultar la fecha que se está viendo (o hoy, si aún no hay ninguna) y las reservas en curso. */
    fun reintentar() {
        consultar(_estado.value.fecha)
        cargarEnCurso()
    }

    /** Deslizar hacia abajo para actualizar: la misma fecha, sin perder los bloques elegidos que sigan libres. */
    fun refrescar() {
        if (_estado.value.fechasPermitidas.isEmpty()) return reintentar()
        consultar(_estado.value.fecha, ModoCarga.DESLIZAR)
        cargarEnCurso()
    }

    /**
     * Al volver a la pantalla (de confirmar, de pagar, de otra sección o del fondo): recarga sin mostrar
     * nada, salvo que esté cargando o acabe de cargar.
     */
    fun alVolver() {
        val e = _estado.value
        if (e.cargando || e.refrescando || marca.reciente()) return
        consultar(e.fecha, ModoCarga.SILENCIOSA)
        cargarEnCurso()
    }

    /**
     * Las reservas que esperan comprobante. Es un aviso de apoyo: si falla, la disponibilidad se
     * sigue mostrando y el aviso simplemente no aparece.
     */
    private fun cargarEnCurso() {
        viewModelScope.launch {
            reservas.enCurso().onSuccess { lista -> _estado.update { it.copy(enCurso = lista) } }
        }
    }

    fun cambiarFecha(fecha: LocalDate) {
        if (fecha == _estado.value.fecha && _estado.value.error == null) return
        consultar(fecha)
    }

    fun cambiarCancha(id: Long) = _estado.update { it.copy(canchaId = id, seleccionados = emptySet()) }

    /** Marca o desmarca un bloque libre. Los ocupados no se pueden marcar. */
    fun alternarBloque(inicio: String) = _estado.update { e ->
        val bloque = e.cancha?.bloques?.firstOrNull { it.inicio == inicio }
        if (bloque == null || bloque.ocupado) {
            e
        } else {
            e.copy(seleccionados = if (inicio in e.seleccionados) e.seleccionados - inicio else e.seleccionados + inicio)
        }
    }

    /**
     * Cambiar de fecha borra los bloques elegidos. Actualizar la misma fecha ([ModoCarga.DESLIZAR] o
     * [ModoCarga.SILENCIOSA]) conserva los que sigan libres: si otro cliente tomó uno, ese se desmarca.
     */
    private fun consultar(fecha: LocalDate?, modo: ModoCarga = ModoCarga.COMPLETA) {
        consulta?.cancel()
        _estado.update {
            when (modo) {
                ModoCarga.COMPLETA ->
                    it.copy(cargando = true, refrescando = false, error = null, fecha = fecha ?: it.fecha, seleccionados = emptySet())
                ModoCarga.DESLIZAR -> it.copy(refrescando = true)
                ModoCarga.SILENCIOSA -> it
            }
        }
        consulta = viewModelScope.launch {
            disponibilidad.consultar(fecha)
                .onSuccess { d ->
                    marca.marcar()
                    _estado.update { e ->
                        val canchaId = e.canchaId?.takeIf { id -> d.canchas.any { it.id == id } } ?: d.canchas.firstOrNull()?.id
                        val libres = d.canchas.firstOrNull { it.id == canchaId }?.bloques.orEmpty()
                            .filter { !it.ocupado }.map { it.inicio }.toSet()
                        e.copy(
                            cargando = false,
                            refrescando = false,
                            error = null,
                            fecha = LocalDate.parse(d.fecha),
                            fechasPermitidas = d.fechasPermitidas.map(LocalDate::parse),
                            canchas = d.canchas,
                            canchaId = canchaId,
                            seleccionados = if (canchaId == e.canchaId) e.seleccionados intersect libres else emptySet(),
                        )
                    }
                }
                .onFailure { falla ->
                    _estado.update {
                        if (modo == ModoCarga.COMPLETA || it.fechasPermitidas.isEmpty()) {
                            it.copy(cargando = false, refrescando = false, error = falla.aMensajeError())
                        } else {
                            it.copy(refrescando = false)
                        }
                    }
                }
        }
    }
}
