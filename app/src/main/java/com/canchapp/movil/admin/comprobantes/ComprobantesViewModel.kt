package com.canchapp.movil.admin.comprobantes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.canchapp.movil.admin.comprobantes.data.ComprobantePendienteDto
import com.canchapp.movil.admin.comprobantes.data.ComprobantesRepository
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
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Lo que acaba de hacer el administrador, para el aviso de confirmación. */
enum class Revision { APROBADO, RECHAZADO }

/**
 * Estado de la pantalla 8 · Comprobantes (RF-09).
 *
 * @param seleccionado el comprobante abierto en detalle; `null` muestra la lista
 * @param ultimaRevision lo último que se aprobó o rechazó, para el aviso de éxito
 */
data class EstadoComprobantes(
    val cargando: Boolean = true,
    val error: MensajeError? = null,
    val pendientes: List<ComprobantePendienteDto> = emptyList(),
    val seleccionado: ComprobantePendienteDto? = null,
    val revisando: Boolean = false,
    val errorRevision: MensajeError? = null,
    val ultimaRevision: Revision? = null,
    /** Se está actualizando por el gesto de deslizar. */
    val refrescando: Boolean = false,
)

/**
 * Pantalla 8 · Verificación de comprobantes (RF-09).
 *
 * Lista los comprobantes en verificación y deja aprobarlos o rechazarlos con un motivo. Si otro
 * administrador se adelantó, muestra el mensaje del backend y recarga la lista.
 */
@HiltViewModel
class ComprobantesViewModel @Inject constructor(
    private val comprobantes: ComprobantesRepository,
    tiempoReal: CanalTiempoReal = SinTiempoReal,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoComprobantes())
    val estado: StateFlow<EstadoComprobantes> = _estado.asStateFlow()

    private val marca = MarcaDeCarga()

    init {
        cargar()
        // RNF-14: un comprobante recién subido o revisado en el panel aparece o sale de la lista.
        viewModelScope.launch {
            tiempoReal.cambios.collect { cambio ->
                // Los bloqueos no tocan los comprobantes.
                if (cambio is CambioEnVivo.Disponibilidad) return@collect
                val e = _estado.value
                if (e.cargando || e.refrescando || e.revisando) return@collect
                cargar(ModoCarga.SILENCIOSA)
            }
        }
    }

    /** La primera carga, «Reintentar» y después de revisar uno. */
    fun cargar() = cargar(ModoCarga.COMPLETA)

    /** Deslizar hacia abajo para actualizar. */
    fun refrescar() = cargar(ModoCarga.DESLIZAR)

    /** Al volver a la pantalla: recarga sin mostrar nada, salvo que esté ocupada o acabe de cargar. */
    fun alVolver() {
        val e = _estado.value
        if (e.cargando || e.refrescando || e.revisando || marca.reciente()) return
        cargar(ModoCarga.SILENCIOSA)
    }

    private fun cargar(modo: ModoCarga) {
        _estado.update {
            when (modo) {
                ModoCarga.COMPLETA -> it.copy(cargando = it.pendientes.isEmpty(), error = null)
                ModoCarga.DESLIZAR -> it.copy(refrescando = true)
                ModoCarga.SILENCIOSA -> it
            }
        }
        viewModelScope.launch {
            comprobantes.pendientes()
                .onSuccess { lista ->
                    marca.marcar()
                    _estado.update { e ->
                        // Si el abierto ya no está pendiente (otro lo revisó), se vuelve a la lista.
                        val sigue = e.seleccionado?.let { s -> lista.firstOrNull { it.reservaId == s.reservaId } }
                        e.copy(cargando = false, refrescando = false, error = null, pendientes = lista, seleccionado = sigue)
                    }
                }
                .onFailure { falla ->
                    _estado.update {
                        if (modo == ModoCarga.COMPLETA || it.pendientes.isEmpty()) {
                            it.copy(cargando = false, refrescando = false, error = falla.aMensajeError())
                        } else {
                            it.copy(refrescando = false)
                        }
                    }
                }
        }
    }

    /** Imagen del comprobante, por el endpoint autenticado del backend. */
    fun urlImagen(reservaId: Long): String = comprobantes.urlImagen(reservaId)

    fun abrir(comprobante: ComprobantePendienteDto) =
        _estado.update { it.copy(seleccionado = comprobante, errorRevision = null, ultimaRevision = null) }

    fun cerrar() = _estado.update { it.copy(seleccionado = null, errorRevision = null) }

    fun aprobar() = revisar(Revision.APROBADO) { id -> comprobantes.aprobar(id) }

    /** El motivo lo valida el backend (obligatorio y de hasta 300 caracteres, RN-06). */
    fun rechazar(motivo: String) = revisar(Revision.RECHAZADO) { id -> comprobantes.rechazar(id, motivo.trim()) }

    private fun revisar(revision: Revision, accion: suspend (Long) -> Result<*>) {
        val actual = _estado.value.seleccionado ?: return
        if (_estado.value.revisando) return
        _estado.update { it.copy(revisando = true, errorRevision = null) }
        viewModelScope.launch {
            accion(actual.reservaId)
                .onSuccess {
                    _estado.update { e ->
                        e.copy(
                            revisando = false,
                            seleccionado = null,
                            ultimaRevision = revision,
                            pendientes = e.pendientes.filterNot { it.reservaId == actual.reservaId },
                        )
                    }
                }
                .onFailure { falla ->
                    val mensaje = falla.aMensajeError()
                    _estado.update { it.copy(revisando = false, errorRevision = mensaje) }
                    // 409: otro administrador ya la revisó o cambió; la lista se pone al día.
                    if (mensaje is MensajeError.DelServidor && mensaje.codigo in CODIGOS_YA_REVISADA) cargar()
                }
        }
    }

    private companion object {
        val CODIGOS_YA_REVISADA = setOf("RESERVA_MODIFICADA", "TRANSICION_INVALIDA")
    }
}
