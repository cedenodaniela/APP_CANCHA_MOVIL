package com.canchapp.movil.avisos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.canchapp.movil.avisos.data.AvisoDto
import com.canchapp.movil.avisos.data.AvisosRepository
import com.canchapp.movil.core.red.MarcaDeCarga
import com.canchapp.movil.core.red.MensajeError
import com.canchapp.movil.core.red.ModoCarga
import com.canchapp.movil.core.red.aMensajeError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Estado de la pantalla 6 · Avisos (RF-16).
 *
 * @param hayMas quedan avisos más viejos por pedir
 */
data class EstadoAvisos(
    val cargando: Boolean = true,
    val cargandoMas: Boolean = false,
    /** Se está actualizando por el gesto de deslizar. */
    val refrescando: Boolean = false,
    val error: MensajeError? = null,
    val avisos: List<AvisoDto> = emptyList(),
    val noLeidos: Long = 0,
    val hayMas: Boolean = false,
    /** Falló marcar o pedir más: se avisa sin perder la lista. */
    val errorAccion: MensajeError? = null,
)

/**
 * Pantalla 6 · Avisos del cliente o del administrador (RF-16).
 *
 * Pide los avisos por páginas, del más nuevo al más viejo, y los vuelve a pedir al regresar a la pantalla
 * o al deslizar hacia abajo. Tocar un aviso lo marca como leído; también se pueden marcar todos. Cada
 * usuario ve solo los suyos: lo garantiza el backend.
 */
@HiltViewModel
class AvisosViewModel @Inject constructor(
    private val avisos: AvisosRepository,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoAvisos())
    val estado: StateFlow<EstadoAvisos> = _estado.asStateFlow()

    private var pagina = 0
    private val marca = MarcaDeCarga()

    init {
        cargar(ModoCarga.COMPLETA)
    }

    /** «Reintentar» después de un error. */
    fun recargar() = cargar(ModoCarga.COMPLETA)

    /** Deslizar hacia abajo para actualizar. */
    fun refrescar() = cargar(ModoCarga.DESLIZAR)

    /** Al volver a la pantalla: recarga sin mostrar nada, salvo que esté cargando o acabe de cargar. */
    fun alVolver() {
        val e = _estado.value
        if (e.cargando || e.refrescando || marca.reciente()) return
        cargar(ModoCarga.SILENCIOSA)
    }

    /** Siempre desde la primera página: los avisos nuevos llegan arriba. */
    private fun cargar(modo: ModoCarga) {
        _estado.update {
            when (modo) {
                ModoCarga.COMPLETA -> it.copy(cargando = true, error = null, errorAccion = null)
                ModoCarga.DESLIZAR -> it.copy(refrescando = true, errorAccion = null)
                ModoCarga.SILENCIOSA -> it
            }
        }
        viewModelScope.launch {
            avisos.pagina(0)
                .onSuccess { p ->
                    pagina = 0
                    marca.marcar()
                    _estado.update {
                        it.copy(
                            cargando = false, refrescando = false, error = null, avisos = p.avisos, noLeidos = p.noLeidos,
                            hayMas = p.avisos.size.toLong() < p.total,
                        )
                    }
                }
                .onFailure { falla ->
                    _estado.update {
                        when {
                            // Sin nada que mostrar, el error ocupa la pantalla con «Reintentar».
                            modo == ModoCarga.COMPLETA || it.avisos.isEmpty() ->
                                it.copy(cargando = false, refrescando = false, error = falla.aMensajeError())
                            modo == ModoCarga.DESLIZAR -> it.copy(refrescando = false, errorAccion = falla.aMensajeError())
                            else -> it
                        }
                    }
                }
        }
    }

    fun cargarMas() {
        val actual = _estado.value
        if (!actual.hayMas || actual.cargandoMas || actual.cargando) return
        _estado.update { it.copy(cargandoMas = true, errorAccion = null) }
        viewModelScope.launch {
            avisos.pagina(pagina + 1)
                .onSuccess { p ->
                    pagina += 1
                    _estado.update {
                        // Si llegó un aviso nuevo mientras tanto, la página corre uno: se evita repetirlo.
                        val juntos = (it.avisos + p.avisos).distinctBy(AvisoDto::id)
                        it.copy(cargandoMas = false, avisos = juntos, noLeidos = p.noLeidos, hayMas = juntos.size.toLong() < p.total)
                    }
                }
                .onFailure { falla -> _estado.update { it.copy(cargandoMas = false, errorAccion = falla.aMensajeError()) } }
        }
    }

    /** Abrir un aviso lo marca como leído. Si ya estaba leído, no se llama al backend. */
    fun marcarLeido(aviso: AvisoDto) {
        if (aviso.leido) return
        _estado.update { e -> e.copy(avisos = e.avisos.map { if (it.id == aviso.id) it.copy(leido = true) else it }) }
        viewModelScope.launch {
            avisos.marcarLeido(aviso)
                .onSuccess { _estado.update { it.copy(noLeidos = (it.noLeidos - 1).coerceAtLeast(0)) } }
                .onFailure { falla ->
                    _estado.update { e ->
                        e.copy(
                            avisos = e.avisos.map { if (it.id == aviso.id) it.copy(leido = false) else it },
                            errorAccion = falla.aMensajeError(),
                        )
                    }
                }
        }
    }

    fun marcarTodosLeidos() {
        if (_estado.value.noLeidos == 0L && _estado.value.avisos.all { it.leido }) return
        viewModelScope.launch {
            avisos.marcarTodosLeidos()
                .onSuccess { _estado.update { e -> e.copy(noLeidos = 0, avisos = e.avisos.map { it.copy(leido = true) }) } }
                .onFailure { falla -> _estado.update { it.copy(errorAccion = falla.aMensajeError()) } }
        }
    }
}
