package com.canchapp.movil.cliente.reservar.data

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import retrofit2.Retrofit
import retrofit2.create
import retrofit2.http.Body
import retrofit2.http.POST
import javax.inject.Inject
import javax.inject.Singleton

/** Lo que el cliente quiere reservar: el inicio de cada bloque elegido («17:30»). */
@Serializable
data class SolicitudReservaDto(
    val canchaId: Long,
    val fecha: String,
    val bloques: List<String>,
)

/** Respuesta de `POST /reservas/cotizacion`: el total y el plazo los calcula el backend. */
@Serializable
data class CotizacionDto(
    val canchaId: Long,
    val cancha: String,
    val fecha: String,
    val inicio: String,
    val fin: String,
    val metodoPago: String,
    val total: String,
    val minutosParaComprobante: Int,
)

/** La reserva creada. `venceComprobanteEn` es un instante ISO-8601 («2026-11-28T15:15:00Z»). */
@Serializable
data class ReservaDto(
    val id: Long,
    val canchaId: Long,
    val cancha: String,
    val fecha: String,
    val inicio: String,
    val fin: String,
    val estado: String,
    val metodoPago: String,
    val total: String,
    val venceComprobanteEn: String? = null,
)

/** Reservas del cliente contra el backend (RF-07). */
interface ReservasApi {

    @POST("reservas/cotizacion")
    suspend fun cotizar(@Body solicitud: SolicitudReservaDto): CotizacionDto

    @POST("reservas")
    suspend fun reservar(@Body solicitud: SolicitudReservaDto): ReservaDto
}

/**
 * Reservas del cliente (RF-07).
 *
 * No repite reglas: si los bloques no son consecutivos o alguien más tomó el horario, el backend lo
 * dice con su mensaje (400 o 409 `HORARIO_OCUPADO`) y la pantalla lo muestra.
 */
@Singleton
class ReservasRepository @Inject constructor(
    private val api: ReservasApi,
) {

    suspend fun cotizar(solicitud: SolicitudReservaDto): Result<CotizacionDto> = intentar { api.cotizar(solicitud) }

    suspend fun reservar(solicitud: SolicitudReservaDto): Result<ReservaDto> = intentar { api.reservar(solicitud) }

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
object ModuloReservas {

    @Provides
    @Singleton
    fun reservasApi(retrofit: Retrofit): ReservasApi = retrofit.create()
}
