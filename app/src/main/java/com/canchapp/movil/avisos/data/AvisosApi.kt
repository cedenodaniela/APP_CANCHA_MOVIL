package com.canchapp.movil.avisos.data

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import retrofit2.Retrofit
import retrofit2.create
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Un aviso de la pantalla «Avisos» (RF-16). `tipo` es el de `TipoAviso` del backend; `creadoEn` es un
 * instante ISO-8601 que la app muestra en la zona del complejo.
 */
@Serializable
data class AvisoDto(
    val id: Long,
    val tipo: String,
    val titulo: String,
    val mensaje: String,
    val reservaId: Long? = null,
    val creadoEn: String,
    val leido: Boolean,
)

@Serializable
data class PaginaAvisosDto(
    val avisos: List<AvisoDto> = emptyList(),
    val pagina: Int = 0,
    val tamano: Int = 20,
    val total: Long = 0,
    val noLeidos: Long = 0,
)

@Serializable
data class NoLeidosDto(val noLeidos: Long)

@Serializable
data class DispositivoDto(val token: String)

/** Avisos y registro del celular para los push (RF-16). Sirve igual al cliente y al administrador. */
interface AvisosApi {

    @GET("avisos")
    suspend fun avisos(@Query("pagina") pagina: Int, @Query("tamano") tamano: Int): PaginaAvisosDto

    @GET("avisos/no-leidos")
    suspend fun noLeidos(): NoLeidosDto

    @POST("avisos/{id}/leido")
    suspend fun marcarLeido(@Path("id") id: Long)

    @POST("avisos/leidos")
    suspend fun marcarTodosLeidos()

    @POST("dispositivos")
    suspend fun registrarDispositivo(@Body dispositivo: DispositivoDto)

    /** El token va en el cuerpo, no en la URL, para que no quede en los registros del servidor. */
    @POST("dispositivos/baja")
    suspend fun eliminarDispositivo(@Body dispositivo: DispositivoDto)
}

/**
 * Avisos del usuario con sesión (RF-16).
 *
 * Guarda cuántos faltan por leer en [noLeidos], para la insignia de la barra del cliente y del menú del
 * administrador. Se actualiza al consultar los avisos, al marcarlos y cuando llega un push.
 */
@Singleton
class AvisosRepository @Inject constructor(
    private val api: AvisosApi,
) {

    private val _noLeidos = MutableStateFlow(0L)
    val noLeidos: StateFlow<Long> = _noLeidos.asStateFlow()

    suspend fun pagina(pagina: Int, tamano: Int = TAMANO_PAGINA): Result<PaginaAvisosDto> =
        intentar { api.avisos(pagina, tamano) }.onSuccess { p -> _noLeidos.value = p.noLeidos }

    /** Vuelve a pedir el número para la insignia. Si falla (sin red), se queda el que había. */
    suspend fun actualizarNoLeidos(): Result<Long> =
        intentar { api.noLeidos().noLeidos }.onSuccess { _noLeidos.value = it }

    suspend fun marcarLeido(aviso: AvisoDto): Result<Unit> =
        intentar { api.marcarLeido(aviso.id) }.onSuccess {
            if (!aviso.leido) _noLeidos.update { (it - 1).coerceAtLeast(0) }
        }

    suspend fun marcarTodosLeidos(): Result<Unit> =
        intentar { api.marcarTodosLeidos() }.onSuccess { _noLeidos.value = 0 }

    suspend fun registrarDispositivo(token: String): Result<Unit> = intentar { api.registrarDispositivo(DispositivoDto(token)) }

    suspend fun eliminarDispositivo(token: String): Result<Unit> = intentar { api.eliminarDispositivo(DispositivoDto(token)) }

    /** Al cerrar sesión: el siguiente usuario no hereda la insignia. */
    fun olvidar() {
        _noLeidos.value = 0
    }

    private inline fun <T> intentar(bloque: () -> T): Result<T> =
        try {
            Result.success(bloque())
        } catch (cancelada: CancellationException) {
            throw cancelada
        } catch (error: Exception) {
            Result.failure(error)
        }

    companion object {
        const val TAMANO_PAGINA = 20
    }
}

@Module
@InstallIn(SingletonComponent::class)
object ModuloAvisos {

    @Provides
    @Singleton
    fun avisosApi(retrofit: Retrofit): AvisosApi = retrofit.create()
}
