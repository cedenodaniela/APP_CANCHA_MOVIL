package com.canchapp.movil.admin.reportes.data

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import retrofit2.Retrofit
import retrofit2.create
import retrofit2.http.GET
import retrofit2.http.Query
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reporte de un rango de fechas (RF-17). Todo lo calcula el backend: la app no suma ni divide nada,
 * solo lo muestra. Los montos y las horas llegan como texto para no perder decimales.
 */
@Serializable
data class ReporteDto(
    val desde: String,
    val hasta: String,
    val ocupacion: OcupacionDto,
    val porCancha: List<OcupacionCanchaDto> = emptyList(),
    /** Ocupación por franja de las tarifas (de día, de noche…). */
    val porFranja: List<OcupacionFranjaDto> = emptyList(),
    val ingresos: IngresosDto,
    val reservas: ConteosDto,
    val porDia: List<DiaDto> = emptyList(),
    /** Clientes con reservas «No asistió» en el rango, de más a menos (RN-08). */
    val inasistentes: List<InasistenteDto> = emptyList(),
)

/** `porcentaje` va de 0 a 100, con un decimal. */
@Serializable
data class OcupacionDto(val horasDisponibles: String, val horasReservadas: String, val porcentaje: String)

@Serializable
data class OcupacionCanchaDto(
    val id: Long,
    val nombre: String,
    val ocupacion: OcupacionDto,
    val porFranja: List<OcupacionFranjaDto> = emptyList(),
)

/** Una franja de las tarifas, con horas «HH:mm». */
@Serializable
data class OcupacionFranjaDto(val inicio: String, val fin: String, val ocupacion: OcupacionDto)

@Serializable
data class InasistenteDto(val clienteId: Long, val nombre: String, val telefono: String? = null, val inasistencias: Int)

/** `cobrado` = transferencias + efectivo. El saldo a favor aplicado no es dinero nuevo y va aparte. */
@Serializable
data class IngresosDto(val transferencias: String, val efectivo: String, val cobrado: String, val saldoAplicado: String)

@Serializable
data class ConteosDto(
    val pagadas: Int,
    val canceladas: Int,
    val saldoPorCancelaciones: String,
    val expiradas: Int,
    val rechazadas: Int,
    val inasistencias: Int,
)

@Serializable
data class DiaDto(val fecha: String, val horasReservadas: String, val cobrado: String)

/** Reportes del administrador contra el backend (RF-17). */
interface ReportesApi {

    @GET("reportes")
    suspend fun reporte(@Query("desde") desde: String?, @Query("hasta") hasta: String?): ReporteDto
}

@Singleton
class ReportesRepository @Inject constructor(
    private val api: ReportesApi,
) {

    /** Sin fechas, el backend devuelve la última semana con hoy (en la zona del complejo). */
    suspend fun reporte(desde: LocalDate?, hasta: LocalDate?): Result<ReporteDto> =
        try {
            Result.success(api.reporte(desde?.toString(), hasta?.toString()))
        } catch (cancelada: CancellationException) {
            throw cancelada
        } catch (error: Exception) {
            Result.failure(error)
        }
}

@Module
@InstallIn(SingletonComponent::class)
object ModuloReportes {

    @Provides
    @Singleton
    fun reportesApi(retrofit: Retrofit): ReportesApi = retrofit.create()
}
