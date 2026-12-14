package com.canchapp.movil.admin.comprobantes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.canchapp.movil.admin.comprobantes.data.ComprobanteHistorialDto
import com.canchapp.movil.admin.comprobantes.data.ComprobantesRepository
import com.canchapp.movil.admin.comprobantes.data.FiltroHistorial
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
import javax.inject.Inject

/**
 * Estado del historial de comprobantes (RF-09).
 *
 * @param seleccionado el comprobante abierto en detalle, solo para ver
 */
data class EstadoHistorial(
    val filtro: FiltroHistorial = FiltroHistorial.TODOS,
    val cargando: Boolean = true,
    val refrescando: Boolean = false,
    val cargandoMas: Boolean = false,
    val error: MensajeError? = null,
    val comprobantes: List<ComprobanteHistorialDto> = emptyList(),
    val hayMas: Boolean = false,
    val seleccionado: ComprobanteHistorialDto? = null,
)

/**
 * Historial de comprobantes del administrador (RF-09): todos, aprobados o rechazados, del más reciente al
 * más antiguo y por páginas. Solo para consultar: aprobar y rechazar se hace en «Por revisar».
 */
@HiltViewModel
class HistorialComprobantesViewModel @Inject constructor(
    private val comprobantes: ComprobantesRepository,
    tiempoReal: CanalTiempoReal = SinTiempoReal,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoHistorial())
    val estado: StateFlow<EstadoHistorial> = _estado.asStateFlow()

    private var pagina = 0
    private var consulta: Job? = null
    private val marca = MarcaDeCarga()

    init {
        cargar(ModoCarga.COMPLETA)
        // RNF-14: una revisión hecha en el panel aparece sin actualizar a mano.
        viewModelScope.launch {
            tiempoReal.cambios.collect { cambio ->
                // Los bloqueos no tocan los comprobantes.
                if (cambio is CambioEnVivo.Disponibilidad) return@collect
                val e = _estado.value
                if (e.cargando || e.refrescando) return@collect
                cargar(ModoCarga.SILENCIOSA)
            }
        }
    }

    fun elegir(filtro: FiltroHistorial) {
        if (filtro == _estado.value.filtro) return
        _estado.update { it.copy(filtro = filtro, comprobantes = emptyList()) }
        cargar(ModoCarga.COMPLETA)
    }

    fun recargar() = cargar(ModoCarga.COMPLETA)

    fun refrescar() = cargar(ModoCarga.DESLIZAR)

    /** Al volver a la pestaña: recarga sin mostrar nada, salvo que esté cargando o acabe de cargar. */
    fun alVolver() {
        val e = _estado.value
        if (e.cargando || e.refrescando || marca.reciente()) return
        cargar(ModoCarga.SILENCIOSA)
    }

    fun cargarMas() {
        val e = _estado.value
        if (!e.hayMas || e.cargandoMas || e.cargando) return
        _estado.update { it.copy(cargandoMas = true) }
        viewModelScope.launch {
            comprobantes.historial(e.filtro, pagina + 1)
                .onSuccess { p ->
                    pagina += 1
                    _estado.update {
                        // Si entró un comprobante nuevo mientras tanto, la página corre uno: no se repite.
                        val juntos = (it.comprobantes + p.comprobantes).distinctBy(ComprobanteHistorialDto::reservaId)
                        it.copy(cargandoMas = false, comprobantes = juntos, hayMas = juntos.size.toLong() < p.total)
                    }
                }
                .onFailure { falla -> _estado.update { it.copy(cargandoMas = false, error = falla.aMensajeError()) } }
        }
    }

    fun abrir(comprobante: ComprobanteHistorialDto) = _estado.update { it.copy(seleccionado = comprobante) }

    fun cerrar() = _estado.update { it.copy(seleccionado = null) }

    fun urlImagen(reservaId: Long): String = comprobantes.urlImagen(reservaId)

    private fun cargar(modo: ModoCarga) {
        consulta?.cancel()
        val filtro = _estado.value.filtro
        _estado.update {
            when (modo) {
                ModoCarga.COMPLETA -> it.copy(cargando = true, refrescando = false, error = null)
                ModoCarga.DESLIZAR -> it.copy(refrescando = true)
                ModoCarga.SILENCIOSA -> it
            }
        }
        consulta = viewModelScope.launch {
            comprobantes.historial(filtro, 0)
                .onSuccess { p ->
                    pagina = 0
                    marca.marcar()
                    _estado.update {
                        it.copy(cargando = false, refrescando = false, error = null, comprobantes = p.comprobantes,
                            hayMas = p.comprobantes.size.toLong() < p.total)
                    }
                }
                .onFailure { falla ->
                    _estado.update {
                        if (modo == ModoCarga.COMPLETA || it.comprobantes.isEmpty()) {
                            it.copy(cargando = false, refrescando = false, error = falla.aMensajeError())
                        } else {
                            it.copy(refrescando = false)
                        }
                    }
                }
        }
    }
}
