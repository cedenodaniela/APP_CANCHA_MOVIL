package com.canchapp.movil.cliente.reservar.data

import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

/** Respuesta de `GET /api/v1/disponibilidad` (RF-06): todo lo que la pantalla muestra, ya resuelto. */
@Serializable
data class DisponibilidadDto(
    val fecha: String,
    /** Las fechas que se pueden elegir, de hoy a hoy + `diasAnticipacion` (RN-02). */
    val fechasPermitidas: List<String>,
    val canchas: List<CanchaDisponibleDto>,
)

/** Una cancha activa con sus bloques del día. */
@Serializable
data class CanchaDisponibleDto(
    val id: Long,
    val nombre: String,
    val bloques: List<BloqueDisponibleDto>,
)

/** Un bloque de 30 minutos. El precio llega como texto con dos decimales («10.00»). */
@Serializable
data class BloqueDisponibleDto(
    val inicio: String,
    val fin: String,
    val ocupado: Boolean,
    val precio: String,
    /**
     * `LIBRE`, `RESERVADO` o `BLOQUEADO` (lo cerró el administrador). Un backend anterior no lo envía:
     * entonces solo se sabe si está [ocupado].
     */
    val estado: String? = null,
) {
    /** El administrador lo cerró (mantenimiento, evento): no es una reserva de otro cliente. */
    val bloqueado: Boolean get() = estado == "BLOQUEADO"
}

/**
 * Disponibilidad de las canchas activas para una fecha (RF-06).
 *
 * Sin `fecha`, el backend consulta hoy. Una fecha fuera de la anticipación responde 400 con el motivo.
 */
interface DisponibilidadApi {

    @GET("disponibilidad")
    suspend fun disponibilidad(@Query("fecha") fecha: String?): DisponibilidadDto
}
