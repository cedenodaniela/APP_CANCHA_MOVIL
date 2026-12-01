package com.canchapp.movil.core.navegacion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.canchapp.movil.avisos.data.AvisosRepository
import com.canchapp.movil.avisos.push.RegistroPush
import com.canchapp.movil.core.red.MarcaDeCarga
import com.canchapp.movil.core.sesion.EstadoSesion
import com.canchapp.movil.core.sesion.SesionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * Expone la sesión a la navegación y permite cerrarla desde cualquier pantalla.
 *
 * Con RF-16 además: al iniciar sesión registra el celular para los push y trae cuántos avisos faltan por
 * leer (la insignia); al cerrarla, da de baja el celular para que el siguiente usuario no reciba los avisos
 * del anterior.
 */
@HiltViewModel
class NavegacionViewModel @Inject constructor(
    private val sesiones: SesionRepository,
    private val avisos: AvisosRepository,
    private val registroPush: RegistroPush,
) : ViewModel() {

    val estado: StateFlow<EstadoSesion> = sesiones.estado

    /** Avisos sin leer del usuario con sesión, para la insignia. */
    val noLeidos: StateFlow<Long> = avisos.noLeidos

    init {
        viewModelScope.launch {
            sesiones.estado
                .filter { it !is EstadoSesion.Cargando }
                .map { (it as? EstadoSesion.Activa)?.sesion?.usuario?.id }
                .distinctUntilChanged()
                .collect { usuario ->
                    if (usuario == null) {
                        avisos.olvidar()
                    } else {
                        avisos.actualizarNoLeidos()
                        registroPush.registrar()
                    }
                }
        }
    }

    private val marcaAvisos = MarcaDeCarga()

    /** La insignia de avisos, con sesión y sin repetir si se pidió hace un momento. */
    fun actualizarAvisos() {
        if (sesiones.estado.value !is EstadoSesion.Activa || marcaAvisos.reciente()) return
        marcaAvisos.marcar()
        viewModelScope.launch { avisos.actualizarNoLeidos() }
    }

    fun cerrarSesion() {
        viewModelScope.launch {
            // Mejor esfuerzo: sin red, la sesión se cierra igual. Si otro usuario entra en este celular,
            // el backend le pasa el token a él.
            withTimeoutOrNull(BAJA_MAXIMA_MS) { registroPush.darDeBaja() }
            sesiones.cerrarSesion()
        }
    }

    private companion object {
        const val BAJA_MAXIMA_MS = 3_000L
    }
}
