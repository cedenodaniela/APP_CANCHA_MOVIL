package com.canchapp.movil.perfil

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.canchapp.movil.core.red.MensajeError
import com.canchapp.movil.core.red.aMensajeError
import com.canchapp.movil.core.sesion.SesionRepository
import com.canchapp.movil.perfil.data.PerfilDto
import com.canchapp.movil.perfil.data.PerfilRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Lo que se edita: nombre, apellido y teléfono. El correo y el rol no se editan (RF-24). */
data class FormularioPerfil(val nombre: String = "", val apellido: String = "", val telefono: String = "")

/**
 * Estado de «Mi perfil».
 *
 * @param errorCarga no se pudo leer el perfil; se ofrece reintentar
 * @param editando se muestra el formulario en lugar de los datos
 * @param error el backend rechazó lo guardado; se muestra su motivo junto al botón
 * @param guardado el último cambio se guardó bien; se confirma hasta la siguiente edición
 */
data class EstadoPerfil(
    val cargando: Boolean = true,
    val errorCarga: MensajeError? = null,
    val perfil: PerfilDto? = null,
    val editando: Boolean = false,
    val formulario: FormularioPerfil = FormularioPerfil(),
    val guardando: Boolean = false,
    val error: MensajeError? = null,
    val guardado: Boolean = false,
)

/**
 * Pantalla 18 · Mi perfil (RF-24), para el cliente y el administrador.
 *
 * Muestra lo que envía el backend, incluido el saldo y el pago en efectivo del cliente: la app no los
 * calcula. Al guardar, actualiza el nombre de la sesión para que el menú lateral lo muestre enseguida.
 */
@HiltViewModel
class PerfilViewModel @Inject constructor(
    private val perfiles: PerfilRepository,
    private val sesion: SesionRepository,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoPerfil())
    val estado: StateFlow<EstadoPerfil> = _estado.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        _estado.update { it.copy(cargando = it.perfil == null, errorCarga = null) }
        viewModelScope.launch {
            perfiles.consultar()
                .onSuccess { p -> _estado.update { it.copy(cargando = false, perfil = p) } }
                .onFailure { falla ->
                    _estado.update {
                        // Si ya había datos, se quedan; solo una primera carga fallida ofrece reintentar.
                        if (it.perfil == null) it.copy(cargando = false, errorCarga = falla.aMensajeError()) else it.copy(cargando = false)
                    }
                }
        }
    }

    /** Abre el formulario con los datos actuales. */
    fun empezarEdicion() {
        val p = _estado.value.perfil ?: return
        _estado.update {
            it.copy(
                editando = true,
                formulario = FormularioPerfil(p.nombre, p.apellido, p.telefono.orEmpty()),
                error = null,
                guardado = false,
            )
        }
    }

    fun cancelarEdicion() = _estado.update { it.copy(editando = false, error = null) }

    fun editar(cambio: FormularioPerfil.() -> FormularioPerfil) =
        _estado.update { it.copy(formulario = it.formulario.cambio(), error = null) }

    fun guardar() {
        val actual = _estado.value
        if (actual.guardando || !actual.editando) return

        _estado.update { it.copy(guardando = true, error = null) }
        val f = actual.formulario
        viewModelScope.launch {
            perfiles.actualizar(f.nombre, f.apellido, f.telefono)
                .onSuccess { p ->
                    sesion.actualizarNombre(p.nombre)
                    _estado.update { it.copy(guardando = false, editando = false, guardado = true, perfil = p) }
                }
                .onFailure { falla -> _estado.update { it.copy(guardando = false, error = falla.aMensajeError()) } }
        }
    }
}
