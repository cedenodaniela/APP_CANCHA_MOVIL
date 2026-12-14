package com.canchapp.movil.cliente.reservar.data

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.create
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import javax.inject.Inject
import javax.inject.Singleton

/** Lo que el cliente quiere reservar: el inicio de cada bloque elegido («17:30»). */
@Serializable
data class SolicitudReservaDto(
    val canchaId: Long,
    val fecha: String,
    val bloques: List<String>,
    /** `TRANSFERENCIA` o `EFECTIVO` (RF-10); sin él, el backend usa transferencia. */
    val metodoPago: String? = null,
    /** Usar el saldo a favor (RF-11); sin él, no se usa. */
    val usarSaldo: Boolean? = null,
)

/** Un método de pago y si el cliente puede usarlo ahora; si no, `motivo` explica por qué (RN-07, RN-08). */
@Serializable
data class OpcionPagoDto(
    val metodo: String,
    val disponible: Boolean,
    val motivo: String? = null,
)

/** Métodos de pago que entiende la app. */
object MetodosPago {
    const val TRANSFERENCIA = "TRANSFERENCIA"
    const val EFECTIVO = "EFECTIVO"
    const val SALDO_FAVOR = "SALDO_FAVOR"
}

/** Respuesta de `POST /reservas/cotizacion`: el total y el plazo los calcula el backend. */
@Serializable
data class CotizacionDto(
    val canchaId: Long,
    val cancha: String,
    val fecha: String,
    val inicio: String,
    val fin: String,
    val total: String,
    val minutosParaComprobante: Int,
    /** Los métodos que el backend ofrece a este cliente, con su disponibilidad (RF-10). */
    val metodosPago: List<OpcionPagoDto> = emptyList(),
    /** El saldo a favor del cliente, cuánto se aplicaría y lo que quedaría por pagar (RF-11). */
    val saldoDisponible: String = "0.00",
    val saldoAplicable: String = "0.00",
    val montoConSaldo: String? = null,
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
    /** Lo pagado con saldo a favor y lo que falta pagar (RF-11). */
    val saldoAplicado: String = "0.00",
    val montoAPagar: String? = null,
)

/** Cuenta del complejo a la que se transfiere (RF-03). `tipoCuenta` es `AHORROS` o `CORRIENTE`. */
@Serializable
data class DatosBancariosDto(
    val banco: String,
    val tipoCuenta: String,
    val numeroCuenta: String,
    val titular: String,
)

/**
 * Una reserva con lo necesario para pagarla (RF-08). `venceComprobanteEn` es el límite para subir el
 * comprobante: el contador de la pantalla sale de ahí.
 */
@Serializable
data class ReservaDetalleDto(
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
    val motivoRechazo: String? = null,
    val datosBancarios: DatosBancariosDto,
    /** Si se puede cancelar ahora (RN-09), hasta cuándo y cuánto volvería al saldo. Lo decide el backend. */
    val cancelable: Boolean = false,
    val cancelableHasta: String? = null,
    val saldoAlCancelar: String? = null,
    /** Lo pagado con saldo a favor y lo que falta pagar (RF-11). */
    val saldoAplicado: String = "0.00",
    val montoAPagar: String? = null,
)

/** Resultado de cancelar (RF-12): lo que pasó a saldo y el saldo que quedó. */
@Serializable
data class CancelacionDto(
    val reservaId: Long,
    val estado: String,
    val saldoAcreditado: String,
    val saldo: String,
)

/** El saldo a favor del cliente y sus últimos movimientos (RF-11, RF-12). */
@Serializable
data class SaldoDto(val saldo: String, val movimientos: List<MovimientoSaldoDto> = emptyList())

/** Un movimiento del saldo. `suma` dice si aumentó el saldo; `tipo` es `CANCELACION`, `USO` o `DEVOLUCION`. */
@Serializable
data class MovimientoSaldoDto(
    val tipo: String,
    val suma: Boolean,
    val monto: String,
    val fecha: String,
    val reservaId: Long? = null,
)

/** «Mis reservas» (RF-14): una lista con su página. En las próximas siempre viene todo en la página 0. */
@Serializable
data class MisReservasDto(
    val reservas: List<ReservaDetalleDto>,
    val pagina: Int = 0,
    val hayMas: Boolean = false,
)

/** Respuesta de subir el comprobante: la reserva queda `EN_VERIFICACION`. */
@Serializable
data class ComprobanteSubidoDto(val reservaId: Long, val estado: String)

/** Estados de la reserva que la app muestra (los decide el backend). */
object EstadosReserva {
    const val PENDIENTE_COMPROBANTE = "PENDIENTE_COMPROBANTE"
    const val EN_VERIFICACION = "EN_VERIFICACION"
    const val EXPIRADA = "EXPIRADA"
    const val PAGADA = "PAGADA"
    const val RECHAZADA = "RECHAZADA"
    const val CONFIRMADA = "CONFIRMADA"
    const val POR_CERRAR = "POR_CERRAR"
    const val COMPLETADA = "COMPLETADA"
    const val NO_ASISTIO = "NO_ASISTIO"
    const val CANCELADA = "CANCELADA"
}

/** Reservas del cliente contra el backend (RF-07, RF-08). */
interface ReservasApi {

    @POST("reservas/cotizacion")
    suspend fun cotizar(@Body solicitud: SolicitudReservaDto): CotizacionDto

    @POST("reservas")
    suspend fun reservar(@Body solicitud: SolicitudReservaDto): ReservaDto

    @GET("reservas/{id}")
    suspend fun detalle(@Path("id") id: Long): ReservaDetalleDto

    @GET("reservas/en-curso")
    suspend fun enCurso(): List<ReservaDetalleDto>

    /** @param vista `proximas` o `historial` */
    @GET("reservas/mias")
    suspend fun mias(@Query("vista") vista: String, @Query("pagina") pagina: Int): MisReservasDto

    @POST("reservas/{id}/cancelar")
    suspend fun cancelar(@Path("id") id: Long): CancelacionDto

    @GET("saldo")
    suspend fun saldo(): SaldoDto

    /** El comprobante va en la parte `comprobante`, en JPG o PNG de hasta 5 MB; el backend lo guarda como WebP. */
    @Multipart
    @PUT("reservas/{id}/comprobante")
    suspend fun subirComprobante(@Path("id") id: Long, @Part comprobante: MultipartBody.Part): ComprobanteSubidoDto
}

/**
 * Reservas del cliente (RF-07, RF-08).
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

    /** La reserva con los datos bancarios. Si su plazo pasó, el backend ya la devuelve `EXPIRADA`. */
    suspend fun detalle(id: Long): Result<ReservaDetalleDto> = intentar { api.detalle(id) }

    /** Las reservas que esperan su comprobante, para volver a pagarlas (RF-08). */
    suspend fun enCurso(): Result<List<ReservaDetalleDto>> = intentar { api.enCurso() }

    /** Las reservas vigentes del cliente, de la más cercana a la más lejana (RF-14). */
    suspend fun proximas(): Result<List<ReservaDetalleDto>> = intentar { api.mias("proximas", 0).reservas }

    /** Una página del historial, de la más reciente a la más antigua (RF-14). La primera es la 0. */
    suspend fun historial(pagina: Int): Result<MisReservasDto> = intentar { api.mias("historial", pagina) }

    /**
     * Cancela la reserva (RF-12). Si está en verificación, el backend no la cancela, avisa al
     * administrador y responde 409 `RESERVA_EN_VERIFICACION` (RN-11).
     */
    suspend fun cancelar(id: Long): Result<CancelacionDto> = intentar { api.cancelar(id) }

    /** El saldo a favor y sus últimos movimientos (RF-11, RF-12). */
    suspend fun saldo(): Result<SaldoDto> = intentar { api.saldo() }

    /** @param jpg la foto ya preparada por [com.canchapp.movil.core.imagenes.PreparadorFoto] */
    suspend fun subirComprobante(id: Long, jpg: ByteArray): Result<ComprobanteSubidoDto> = intentar {
        val parte = MultipartBody.Part.createFormData("comprobante", "comprobante.jpg", jpg.toRequestBody(JPEG))
        api.subirComprobante(id, parte)
    }

    private inline fun <T> intentar(bloque: () -> T): Result<T> =
        try {
            Result.success(bloque())
        } catch (cancelada: CancellationException) {
            throw cancelada
        } catch (error: Exception) {
            Result.failure(error)
        }

    private companion object {
        val JPEG = "image/jpeg".toMediaType()
    }
}

@Module
@InstallIn(SingletonComponent::class)
object ModuloReservas {

    @Provides
    @Singleton
    fun reservasApi(retrofit: Retrofit): ReservasApi = retrofit.create()
}
