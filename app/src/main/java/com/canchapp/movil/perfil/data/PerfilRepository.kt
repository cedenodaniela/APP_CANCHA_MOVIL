package com.canchapp.movil.perfil.data

import com.canchapp.movil.auth.data.RespuestaLogin
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/**
 * Lee y guarda «Mi perfil» (RF-24).
 *
 * No valida nada: si un dato no sirve o la contraseña actual no coincide, el backend responde 400 con el
 * motivo y la pantalla lo muestra tal cual.
 */
@Singleton
class PerfilRepository @Inject constructor(
    private val api: PerfilApi,
) {

    suspend fun consultar(): Result<PerfilDto> = intentar { api.perfil() }

    suspend fun actualizar(nombre: String, apellido: String, telefono: String): Result<PerfilDto> =
        intentar { api.actualizar(ActualizacionPerfilDto(nombre.trim(), apellido.trim(), telefono.trim())) }

    /** La sesión nueva que responde el backend: la anterior deja de servir (DERCAS 0.8). */
    suspend fun cambiarContrasena(actual: String, nueva: String): Result<RespuestaLogin> =
        intentar { api.cambiarContrasena(CambioContrasenaDto(actual, nueva)) }

    private inline fun <T> intentar(bloque: () -> T): Result<T> =
        try {
            Result.success(bloque())
        } catch (cancelada: CancellationException) {
            throw cancelada
        } catch (error: Exception) {
            Result.failure(error)
        }
}

@Module
@InstallIn(SingletonComponent::class)
object ModuloPerfil {

    @Provides
    @Singleton
    fun perfilApi(retrofit: Retrofit): PerfilApi = retrofit.create()
}
