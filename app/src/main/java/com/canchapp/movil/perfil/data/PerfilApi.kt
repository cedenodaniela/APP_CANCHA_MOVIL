package com.canchapp.movil.perfil.data

import com.canchapp.movil.auth.data.RespuestaLogin
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.PUT

/**
 * Perfil del usuario con sesión, tal como lo envía `GET /api/v1/usuarios/me` (RF-24).
 *
 * @param cuentaCreadaEl día en que se creó la cuenta («2026-12-14»), para «Cliente desde…»
 * @param cliente solo llega para un cliente; para un administrador es `null`
 */
@Serializable
data class PerfilDto(
    val id: Long,
    val nombre: String,
    val apellido: String,
    val email: String,
    val telefono: String? = null,
    val rol: String,
    val cuentaCreadaEl: String,
    val cliente: ClientePerfilDto? = null,
)

/** Saldo a favor (RF-11), inasistencias y pago en efectivo (RF-10), calculados por el backend. */
@Serializable
data class ClientePerfilDto(val saldoFavor: String, val inasistencias: Int, val pagoEfectivo: PagoEfectivoDto)

/** @param motivo el mismo texto de la confirmación de la reserva; `null` si puede pagar en efectivo */
@Serializable
data class PagoEfectivoDto(val permitido: Boolean, val motivo: String? = null)

/** Lo único que el usuario puede cambiar de su cuenta: el correo y el rol no se envían. */
@Serializable
data class ActualizacionPerfilDto(val nombre: String, val apellido: String, val telefono: String)

@Serializable
data class CambioContrasenaDto(val actual: String, val nueva: String)

/** «Mi perfil» en el backend (RF-24). Todo sale del usuario del token: no hay rutas con id. */
interface PerfilApi {

    /** 200 con el perfil; 401 si la sesión ya no vale. */
    @GET("usuarios/me")
    suspend fun perfil(): PerfilDto

    /** 200 con el perfil guardado; 400 `DATOS_INVALIDOS` si falta el nombre o el apellido. */
    @PATCH("usuarios/me")
    suspend fun actualizar(@Body datos: ActualizacionPerfilDto): PerfilDto

    /**
     * 200 con un token nuevo: el cambio cierra las demás sesiones, también la de este token (DERCAS 0.8).
     * 400 `CONTRASENA_ACTUAL_INCORRECTA` o `DATOS_INVALIDOS` si la nueva es corta.
     */
    @PUT("usuarios/me/contrasena")
    suspend fun cambiarContrasena(@Body cambio: CambioContrasenaDto): RespuestaLogin
}
