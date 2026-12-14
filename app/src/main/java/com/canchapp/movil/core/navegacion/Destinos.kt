package com.canchapp.movil.core.navegacion

import com.canchapp.movil.core.sesion.Rol
import kotlinx.serialization.Serializable

/** Destinos de la app (Navigation Compose con rutas tipadas). Se agregan a medida que llega cada RF. */
sealed interface Destino {

    /** Pantalla 1 · Inicio de sesión (RF-01). */
    @Serializable
    data object InicioSesion : Destino

    /** Pantalla 1 · Registro de clientes (RF-01). */
    @Serializable
    data object Registro : Destino

    /** Pantalla 1 · «¿Olvidaste tu contraseña?» (RF-02). Llega con el correo escrito en el login. */
    @Serializable
    data class Recuperar(val email: String = "") : Destino

    /** Pantalla 1 · Contraseña nueva (RF-02). Se abre desde el enlace del correo, que trae el token. */
    @Serializable
    data class Restablecer(val token: String) : Destino

    /** Pantalla 2 · Disponibilidad y reserva del cliente (RF-06, RF-07). */
    @Serializable
    data object Reservar : Destino

    /** Pantalla 5 · Mis reservas e historial del cliente (RF-14). */
    @Serializable
    data object MisReservas : Destino

    /** Pantalla 3: los bloques elegidos en la disponibilidad, para cotizar y reservar (RF-07). */
    @Serializable
    data class ConfirmarReserva(val canchaId: Long, val fecha: String, val bloques: List<String>) : Destino

    /** Pantalla 4: pagar por transferencia una reserva del cliente (RF-08). */
    @Serializable
    data class Pago(val reservaId: Long) : Destino

    /** Pantalla 10 · Ajustes del complejo, solo del administrador (RF-03). */
    @Serializable
    data object Ajustes : Destino

    /** Pantalla 8 · Verificación de comprobantes del administrador (RF-09). */
    @Serializable
    data object Comprobantes : Destino

    /** Pantalla 9 · Canchas del administrador (RF-04). */
    @Serializable
    data object Canchas : Destino

    /** Pantalla 9 · Alta o edición de una cancha (RF-04). [id] = 0 es una cancha nueva. */
    @Serializable
    data class CanchaFormulario(val id: Long = 0) : Destino

    /** Pantalla 6 · Avisos del cliente, con la barra inferior (RF-16). */
    @Serializable
    data object AvisosCliente : Destino

    /** Pantalla 6 · Avisos del administrador, con el menú lateral (RF-16). */
    @Serializable
    data object AvisosAdministrador : Destino

    /** Pantalla 11 · Reportes del administrador (RF-17). */
    @Serializable
    data object Reportes : Destino

    /** Pantalla 18 · Mi perfil del cliente, encima de su sección y con «atrás» (RF-24). */
    @Serializable
    data object PerfilCliente : Destino

    /** Pantalla 18 · Mi perfil del administrador, con el menú lateral (RF-24). */
    @Serializable
    data object PerfilAdministrador : Destino

    /** Pantalla 7 · Agenda del día del administrador (RF-15). */
    @Serializable
    data object Agenda : Destino
}

/**
 * Pantalla de inicio según el rol (RF-01): el cliente entra a «Reservar» y el administrador a «Agenda».
 */
fun destinoInicio(rol: Rol): Destino = when (rol) {
    Rol.CLIENTE -> Destino.Reservar
    Rol.ADMINISTRADOR -> Destino.Agenda
}
