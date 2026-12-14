package com.canchapp.movil.admin.agenda.data

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import retrofit2.Retrofit
import retrofit2.create
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** La agenda de una fecha (RF-15): las canchas con sus reservas y bloqueos, en orden de hora. */
@Serializable
data class AgendaDto(val fecha: String, val canchas: List<CanchaAgendaDto>)

@Serializable
data class CanchaAgendaDto(
    val id: Long,
    val nombre: String,
    val activa: Boolean = true,
    val reservas: List<ReservaAgendaDto> = emptyList(),
    val bloqueos: List<BloqueoAgendaDto> = emptyList(),
)

/** Una reserva del día, con el cliente y lo que hay que cobrar. `total` lo calcula el backend. */
@Serializable
data class ReservaAgendaDto(
    val id: Long,
    val inicio: String,
    val fin: String,
    val estado: String,
    val metodoPago: String,
    val total: String,
    val cliente: String,
    val telefono: String? = null,
    /** Lo que falta cobrar: el total menos el saldo a favor que usó el cliente (RF-11). */
    val montoAPagar: String? = null,
    /** El backend dice si se puede registrar ahora el pago en efectivo: confirmada o por cerrar (RF-10). */
    val cobrable: Boolean = false,
    /** El backend dice si ya se puede marcar «No asistió»: desde la hora de inicio (RN-08, DERCAS 0.8). */
    val inasistenciaMarcable: Boolean = false,
)

@Serializable
data class BloqueoAgendaDto(val id: Long, val inicio: String, val fin: String, val motivo: String)

/** El estado en que quedó una reserva en efectivo después de cobrarla o marcar la inasistencia (RF-10). */
@Serializable
data class EfectivoDto(val reservaId: Long, val estado: String)

/** Agenda del día contra el backend (RF-15) y cobro en efectivo (RF-10). Solo el administrador. */
interface AgendaApi {

    @GET("agenda")
    suspend fun agenda(@Query("fecha") fecha: String?): AgendaDto

    @POST("reservas/{id}/pago-efectivo")
    suspend fun registrarPago(@Path("id") reservaId: Long): EfectivoDto

    @POST("reservas/{id}/inasistencia")
    suspend fun marcarInasistencia(@Path("id") reservaId: Long): EfectivoDto
}

/** Agenda del día (RF-15). La app no filtra ni ordena: muestra la agenda como la arma el backend. */
@Singleton
class AgendaRepository @Inject constructor(
    private val api: AgendaApi,
) {

    /** @param fecha `null` para hoy (en la zona del complejo, la decide el backend) */
    suspend fun agenda(fecha: LocalDate?): Result<AgendaDto> = intentar { api.agenda(fecha?.toString()) }

    /** El cliente pagó en el complejo: la reserva queda pagada (RF-10). */
    suspend fun registrarPago(reservaId: Long): Result<EfectivoDto> = intentar { api.registrarPago(reservaId) }

    /** El cliente no llegó: la reserva queda «No asistió» (RN-08). */
    suspend fun marcarInasistencia(reservaId: Long): Result<EfectivoDto> = intentar { api.marcarInasistencia(reservaId) }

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
object ModuloAgenda {

    @Provides
    @Singleton
    fun agendaApi(retrofit: Retrofit): AgendaApi = retrofit.create()
}
