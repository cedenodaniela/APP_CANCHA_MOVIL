package com.canchapp.movil.admin.comprobantes.data

import retrofit2.http.Query
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl
import retrofit2.Retrofit
import retrofit2.create
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import javax.inject.Inject
import javax.inject.Singleton

/** Un comprobante por revisar. `total` es el monto que debió transferir el cliente; lo calcula el backend. */
@Serializable
data class ComprobantePendienteDto(
    val reservaId: Long,
    val cliente: String,
    val telefono: String? = null,
    val canchaId: Long,
    val cancha: String,
    val fecha: String,
    val inicio: String,
    val fin: String,
    val total: String,
    val subidoEn: String? = null,
    /** El cliente quiso cancelar mientras esperaba (RN-11): conviene revisarlo primero. */
    val cancelacionSolicitada: Boolean = false,
    /** Lo que debió transferir: el total menos el saldo a favor usado (RF-11). */
    val montoEsperado: String? = null,
)

/** Qué comprobantes ver en el historial; el nombre es el valor que espera el backend. */
enum class FiltroHistorial { TODOS, APROBADOS, RECHAZADOS }

@Serializable
data class SolicitudRechazoDto(val motivo: String)

/**
 * Un comprobante del historial (RF-09). `resultado` es `APROBADO` o `RECHAZADO`, y falta si está por
 * revisar; `revisadoEn` y `revisadoPor` faltan también en los revisados antes de que se guardara quién.
 */
@Serializable
data class ComprobanteHistorialDto(
    val reservaId: Long,
    val cliente: String,
    val telefono: String? = null,
    val cancha: String,
    val fecha: String,
    val inicio: String,
    val fin: String,
    val total: String,
    val montoEsperado: String? = null,
    val estadoReserva: String,
    val subidoEn: String? = null,
    val resultado: String? = null,
    val revisadoEn: String? = null,
    val revisadoPor: String? = null,
    val motivoRechazo: String? = null,
)

@Serializable
data class PaginaComprobantesDto(
    val comprobantes: List<ComprobanteHistorialDto> = emptyList(),
    val pagina: Int = 0,
    val tamano: Int = 20,
    val total: Long = 0,
)

/** El estado en que quedó la reserva: `PAGADA` o `RECHAZADA`. */
@Serializable
data class VerificacionDto(val reservaId: Long, val estado: String)

/** Verificación de comprobantes contra el backend (RF-09). Solo el administrador. */
interface ComprobantesApi {

    @GET("comprobantes/pendientes")
    suspend fun pendientes(): List<ComprobantePendienteDto>

    /** @param estado `POR_REVISAR`, `APROBADOS`, `RECHAZADOS` o `TODOS` */
    @GET("comprobantes")
    suspend fun historial(
        @Query("estado") estado: String,
        @Query("pagina") pagina: Int,
        @Query("tamano") tamano: Int,
    ): PaginaComprobantesDto

    @POST("reservas/{id}/aprobar")
    suspend fun aprobar(@Path("id") reservaId: Long): VerificacionDto

    @POST("reservas/{id}/rechazar")
    suspend fun rechazar(@Path("id") reservaId: Long, @Body solicitud: SolicitudRechazoDto): VerificacionDto
}

/**
 * Comprobantes por verificar (RF-09).
 *
 * No repite reglas: si falta el motivo o la reserva ya fue revisada por otro administrador, el
 * backend lo dice con su mensaje (400 o 409).
 */
@Singleton
class ComprobantesRepository @Inject constructor(
    private val api: ComprobantesApi,
    private val urlApi: HttpUrl,
) {

    suspend fun pendientes(): Result<List<ComprobantePendienteDto>> = intentar { api.pendientes() }

    /** Historial, del más reciente al más antiguo (RF-09). */
    suspend fun historial(filtro: FiltroHistorial, pagina: Int, tamano: Int = TAMANO_PAGINA): Result<PaginaComprobantesDto> =
        intentar { api.historial(filtro.name, pagina, tamano) }

    suspend fun aprobar(reservaId: Long): Result<VerificacionDto> = intentar { api.aprobar(reservaId) }

    suspend fun rechazar(reservaId: Long, motivo: String): Result<VerificacionDto> =
        intentar { api.rechazar(reservaId, SolicitudRechazoDto(motivo)) }

    /** Dirección de la imagen. Pide sesión, así que la carga Coil con el cliente HTTP de la app (RNF-03). */
    fun urlImagen(reservaId: Long): String =
        urlApi.newBuilder().addPathSegments("reservas/$reservaId/comprobante").build().toString()

    companion object {
        const val TAMANO_PAGINA = 20
    }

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
object ModuloComprobantes {

    @Provides
    @Singleton
    fun comprobantesApi(retrofit: Retrofit): ComprobantesApi = retrofit.create()
}
