package com.canchapp.movil.perfil

import com.canchapp.movil.core.sesion.Sesion
import com.canchapp.movil.core.sesion.SesionRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.canchapp.movil.core.red.MensajeError
import com.canchapp.movil.core.red.aMensajeError
import com.canchapp.movil.perfil.data.PerfilRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Estado del cambio de contraseña desde «Mi perfil» (RF-24).
 *
 * @param noCoinciden la nueva y su confirmación son distintas: es un control del formulario, no una regla,
 *                    así que la app lo revisa antes de enviar
 * @param error el backend rechazó el cambio (contraseña actual incorrecta o nueva muy corta)
 * @param cambiada la contraseña ya cambió; la hoja se cierra y se confirma
 */
data class EstadoCambioContrasena(
    val actual: String = "",
    val nueva: String = "",
    val confirmacion: String = "",
    val noCoinciden: Boolean = false,
    val enviando: Boolean = false,
    val error: MensajeError? = null,
    val cambiada: Boolean = false,
)

/** «Cambiar contraseña» de la pantalla 18 (RF-24): pide la actual, la nueva y su confirmación. */
@HiltViewModel
class CambiarContrasenaViewModel @Inject constructor(
    private val perfiles: PerfilRepository,
    private val sesiones: SesionRepository,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoCambioContrasena())
    val estado: StateFlow<EstadoCambioContrasena> = _estado.asStateFlow()

    fun cambiarActual(valor: String) = _estado.update { it.copy(actual = valor, error = null) }

    fun cambiarNueva(valor: String) = _estado.update { it.copy(nueva = valor, noCoinciden = false, error = null) }

    fun cambiarConfirmacion(valor: String) = _estado.update { it.copy(confirmacion = valor, noCoinciden = false, error = null) }

    fun enviar() {
        val e = _estado.value
        if (e.enviando) return
        if (e.nueva != e.confirmacion) {
            _estado.update { it.copy(noCoinciden = true) }
            return
        }
        _estado.update { it.copy(enviando = true, error = null) }
        viewModelScope.launch {
            perfiles.cambiarContrasena(e.actual, e.nueva)
                .onSuccess { respuesta ->
                    // El backend cerró las demás sesiones, también la de este token: se sigue con el nuevo.
                    sesiones.guardar(Sesion(respuesta.token, respuesta.usuario))
                    // Las contraseñas no se quedan en memoria después del cambio.
                    _estado.value = EstadoCambioContrasena(cambiada = true)
                }
                .onFailure { falla -> _estado.update { it.copy(enviando = false, error = falla.aMensajeError()) } }
        }
    }

    /** Al cerrar la hoja: se olvida lo escrito. */
    fun reiniciar() {
        _estado.value = EstadoCambioContrasena()
    }
}
