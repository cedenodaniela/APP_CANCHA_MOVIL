package com.canchapp.movil.admin.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.canchapp.movil.admin.agenda.data.AgendaDto
import com.canchapp.movil.admin.agenda.data.AgendaRepository
import com.canchapp.movil.admin.agenda.data.ReservaAgendaDto
import com.canchapp.movil.core.red.MensajeError
import com.canchapp.movil.core.red.aMensajeError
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
)

/**
 * Pantalla 7 · Agenda del día del administrador (RF-15).
 *
 * Pide al backend la agenda de una fecha y deja pasar al día anterior o al siguiente. «Hoy» lo decide el
 * backend, en la zona del complejo.
 */
@HiltViewModel
class AgendaViewModel @Inject constructor(
    private val agenda: AgendaRepository,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoAgenda())
    val estado: StateFlow<EstadoAgenda> = _estado.asStateFlow()

    /** Si se cambia de día antes de que responda, la consulta anterior se cancela. */
    private var consulta: Job? = null

    init {
        consultar(null)
    }

    fun recargar() = consultar(_estado.value.fecha)

    fun hoy() = consultar(null)

    fun diaAnterior() = _estado.value.fecha?.let { consultar(it.minusDays(1)) }

    fun diaSiguiente() = _estado.value.fecha?.let { consultar(it.plusDays(1)) }

    fun abrir(reserva: ReservaAgendaDto) = _estado.update { it.copy(seleccionada = reserva) }

    fun cerrar() = _estado.update { it.copy(seleccionada = null) }

    private fun consultar(fecha: LocalDate?) {
        consulta?.cancel()
        _estado.update { it.copy(cargando = true, error = null, fecha = fecha ?: it.fecha, seleccionada = null) }
        consulta = viewModelScope.launch {
            agenda.agenda(fecha)
                .onSuccess { a -> _estado.update { it.copy(cargando = false, agenda = a, fecha = LocalDate.parse(a.fecha)) } }
                .onFailure { falla -> _estado.update { it.copy(cargando = false, error = falla.aMensajeError()) } }
        }
    }
}
