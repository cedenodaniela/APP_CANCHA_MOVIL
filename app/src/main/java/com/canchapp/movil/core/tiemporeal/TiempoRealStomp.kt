package com.canchapp.movil.core.tiemporeal

import com.canchapp.movil.core.sesion.EstadoSesion
import com.canchapp.movil.core.sesion.Rol
import com.canchapp.movil.core.sesion.Sesion
import com.canchapp.movil.core.sesion.SesionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Canal de tiempo real de la app (RNF-14).
 *
 * Mientras la app está a la vista y hay sesión, se conecta por WebSocket (STOMP) a `/ws` del backend
 * con el mismo JWT de la API. Con la app en segundo plano se desconecta: ahí los avisos llegan por
 * notificación push (RF-16).
 *
 * - El cliente escucha la disponibilidad (sin datos de otros clientes) y sus propias reservas.
 * - El administrador escucha todas las reservas y comprobantes, y la disponibilidad (bloqueos).
 *
 * Si la conexión se cae, reintenta con espera creciente (de 3 a 30 segundos) y, al volver, avisa
 * [CambioEnVivo.Reconectado] para que las pantallas recarguen lo que pudo perderse.
 */
@Singleton
class TiempoRealStomp internal constructor(
    sesion: Flow<Sesion?>,
    private val conexion: ConexionStomp,
    private val url: String,
    alcance: CoroutineScope,
    private val esperaInicial: Duration = 3.seconds,
    private val esperaMaxima: Duration = 30.seconds,
) : CanalTiempoReal {

    @Inject
    constructor(sesiones: SesionRepository, conexion: ConexionStomp, urlApi: HttpUrl, alcance: CoroutineScope) : this(
        sesion = sesiones.estado.map { (it as? EstadoSesion.Activa)?.sesion },
        conexion = conexion,
        url = urlTiempoReal(urlApi),
        alcance = alcance,
    )

    private val visible = MutableStateFlow(false)
    private val _conectado = MutableStateFlow(false)
    private val _cambios = MutableSharedFlow<CambioEnVivo>(
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    override val cambios: SharedFlow<CambioEnVivo> = _cambios.asSharedFlow()

    /** `true` mientras la conexión está abierta. */
    val conectado: StateFlow<Boolean> = _conectado.asStateFlow()

    init {
        alcance.launch {
            combine(visible, sesion) { aLaVista, actual -> if (aLaVista) actual else null }
                .distinctUntilChanged()
                // Al pasar a segundo plano, cerrar sesión o cambiar de usuario, se cancela la conexión anterior.
                .collectLatest { actual -> if (actual != null) mantenerConexion(actual) }
        }
    }

    /** La Activity avisa cuando la app queda a la vista o deja de estarlo. */
    fun aLaVista(estaALaVista: Boolean) {
        visible.value = estaALaVista
    }

    private suspend fun mantenerConexion(sesion: Sesion) {
        var intentos = 0
        while (true) {
            try {
                val stomp = conexion.conectar(url, sesion.token)
                try {
                    _conectado.value = true
                    if (intentos > 0) _cambios.emit(CambioEnVivo.Reconectado)
                    intentos = 0
                    escuchar(stomp, sesion.usuario.rol)
                } finally {
                    _conectado.value = false
                    withContext(NonCancellable) { runCatching { stomp.cerrar() } }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Sin red, backend caído o conexión cortada: se reintenta.
            }
            delay(espera(intentos))
            intentos++
        }
    }

    private suspend fun escuchar(stomp: SesionStomp, rol: Rol) = coroutineScope {
        for (destino in destinosDe(rol)) {
            launch {
                stomp.suscribir(destino).collect { texto -> interpretar(destino, texto)?.let { _cambios.emit(it) } }
            }
        }
    }

    private fun espera(intentos: Int): Duration {
        val espera = esperaInicial * (1 shl intentos.coerceAtMost(4))
        return if (espera > esperaMaxima) esperaMaxima else espera
    }

    internal companion object {
        const val DISPONIBILIDAD = "/topic/disponibilidad"
        const val RESERVAS_PROPIAS = "/user/queue/reservas"
        const val ADMINISTRACION_RESERVAS = "/topic/administracion/reservas"

        private val json = Json { ignoreUnknownKeys = true }

        fun destinosDe(rol: Rol): List<String> = when (rol) {
            Rol.CLIENTE -> listOf(DISPONIBILIDAD, RESERVAS_PROPIAS)
            Rol.ADMINISTRADOR -> listOf(ADMINISTRACION_RESERVAS, DISPONIBILIDAD)
        }

        /** Un mensaje que no se entiende se descarta: no debe tumbar la conexión. */
        fun interpretar(destino: String, texto: String): CambioEnVivo? = runCatching {
            if (destino == DISPONIBILIDAD) {
                val m = json.decodeFromString(MensajeDisponibilidad.serializer(), texto)
                CambioEnVivo.Disponibilidad(m.canchaId, LocalDate.parse(m.fecha))
            } else {
                val m = json.decodeFromString(MensajeReserva.serializer(), texto)
                CambioEnVivo.Reserva(m.reservaId, m.canchaId, LocalDate.parse(m.fecha), m.estado)
            }
        }.getOrNull()

        /** `http://10.0.2.2:8080/api/v1/` → `ws://10.0.2.2:8080/ws`; con HTTPS, `wss`. */
        fun urlTiempoReal(urlApi: HttpUrl): String =
            urlApi.newBuilder().encodedPath("/ws").build().toString().replaceFirst("http", "ws")
    }

    @Serializable
    private data class MensajeDisponibilidad(val canchaId: Long? = null, val fecha: String)

    @Serializable
    private data class MensajeReserva(val reservaId: Long, val canchaId: Long, val fecha: String, val estado: String)
}
