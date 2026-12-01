package com.canchapp.movil.admin.reportes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.canchapp.movil.admin.reportes.data.ReporteDto
import com.canchapp.movil.admin.reportes.data.ReportesRepository
import com.canchapp.movil.core.red.MarcaDeCarga
import com.canchapp.movil.core.red.MensajeError
import com.canchapp.movil.core.red.ModoCarga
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

/** Los periodos que ofrece la pantalla de reportes. */
enum class Periodo { HOY, SIETE_DIAS, ESTE_MES, MES_ANTERIOR }

/**
 * Estado de la pantalla 11 · Reportes (RF-17).
 *
 * @param hoy la fecha de hoy según el backend (zona del complejo); `null` hasta la primera respuesta
 */
data class EstadoReportes(
    val cargando: Boolean = true,
    val error: MensajeError? = null,
    val periodo: Periodo = Periodo.SIETE_DIAS,
    val hoy: LocalDate? = null,
    val reporte: ReporteDto? = null,
    /** Se está actualizando por el gesto de deslizar. */
    val refrescando: Boolean = false,
)

/**
 * Pantalla 11 · Reportes del administrador (RF-17).
 *
 * La primera consulta va sin fechas: el backend responde la última semana y, con ella, cuál es «hoy» en
 * el complejo. Los demás periodos se arman desde ese «hoy», nunca desde el reloj del teléfono.
 */
@HiltViewModel
class ReportesViewModel @Inject constructor(
    private val reportes: ReportesRepository,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoReportes())
    val estado: StateFlow<EstadoReportes> = _estado.asStateFlow()

    /** Si se cambia de periodo antes de que responda, la consulta anterior se cancela. */
    private var consulta: Job? = null
    private val marca = MarcaDeCarga()

    init {
        consultar(Periodo.SIETE_DIAS)
    }

    fun elegir(periodo: Periodo) {
        if (_estado.value.hoy == null) return
        consultar(periodo)
    }

    /** «Reintentar» después de un error. */
    fun recargar() = consultar(_estado.value.periodo)

    /** Deslizar hacia abajo para actualizar. */
    fun refrescar() = consultar(_estado.value.periodo, ModoCarga.DESLIZAR)

    /** Al volver a la pantalla: recarga sin mostrar nada, salvo que esté cargando o acabe de cargar. */
    fun alVolver() {
        val e = _estado.value
        if (e.cargando || e.refrescando || marca.reciente()) return
        consultar(e.periodo, ModoCarga.SILENCIOSA)
    }

    private fun consultar(periodo: Periodo, modo: ModoCarga = ModoCarga.COMPLETA) {
        consulta?.cancel()
        val hoy = _estado.value.hoy
        val rango = hoy?.let { rango(periodo, it) }
        _estado.update {
            when (modo) {
                ModoCarga.COMPLETA -> it.copy(cargando = true, refrescando = false, error = null, periodo = periodo)
                ModoCarga.DESLIZAR -> it.copy(refrescando = true)
                ModoCarga.SILENCIOSA -> it
            }
        }
        consulta = viewModelScope.launch {
            reportes.reporte(rango?.first, rango?.second)
                .onSuccess { r ->
                    marca.marcar()
                    _estado.update {
                        it.copy(cargando = false, refrescando = false, error = null, reporte = r, hoy = it.hoy ?: LocalDate.parse(r.hasta))
                    }
                }
                .onFailure { falla ->
                    _estado.update {
                        // Si ya hay un reporte, una actualización fallida lo deja a la vista.
                        if (modo == ModoCarga.COMPLETA || it.reporte == null) {
                            it.copy(cargando = false, refrescando = false, error = falla.aMensajeError())
                        } else {
                            it.copy(refrescando = false)
                        }
                    }
                }
        }
    }

    companion object {
        /** Primer y último día de un periodo, con los dos extremos incluidos. */
        fun rango(periodo: Periodo, hoy: LocalDate): Pair<LocalDate, LocalDate> = when (periodo) {
            Periodo.HOY -> hoy to hoy
            Periodo.SIETE_DIAS -> hoy.minusDays(6) to hoy
            Periodo.ESTE_MES -> hoy.withDayOfMonth(1) to hoy
            Periodo.MES_ANTERIOR -> hoy.minusMonths(1).let { it.withDayOfMonth(1) to it.withDayOfMonth(it.lengthOfMonth()) }
        }
    }
}
