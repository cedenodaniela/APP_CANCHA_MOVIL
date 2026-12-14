package com.canchapp.movil.core.tiemporeal

import com.canchapp.movil.core.sesion.Rol
import com.canchapp.movil.core.sesion.Sesion
import com.canchapp.movil.core.sesion.UsuarioSesion
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/** RNF-14 · Canal de tiempo real de la app, con una conexión STOMP falsa. */
@OptIn(ExperimentalCoroutinesApi::class)
class TiempoRealStompTest {

    private val cliente = Sesion("jwt-cliente", UsuarioSesion(7, "Ana", Rol.CLIENTE))
    private val admin = Sesion("jwt-admin", UsuarioSesion(1, "Daniela", Rol.ADMINISTRADOR))
    private val sesion = MutableStateFlow<Sesion?>(null)
    private val conexion = ConexionFalsa()

    private fun TestScope.canal(): Pair<TiempoRealStomp, MutableList<CambioEnVivo>> {
        val canal = TiempoRealStomp(sesion, conexion, "ws://servidor/ws", backgroundScope)
        val recibidos = mutableListOf<CambioEnVivo>()
        backgroundScope.launch { canal.cambios.collect { recibidos += it } }
        runCurrent()
        return canal to recibidos
    }

    @Test
    fun `dada una sesión de cliente, cuando la app queda a la vista, entonces conecta con su token y escucha disponibilidad y sus reservas`() = runTest {
        val (canal, _) = canal()
        sesion.value = cliente
        runCurrent()
        assertTrue("sin estar a la vista no conecta", conexion.abiertas.isEmpty())

        canal.aLaVista(true)
        runCurrent()

        assertEquals(listOf("ws://servidor/ws" to "jwt-cliente"), conexion.abiertas.map { it.url to it.token })
        assertEquals(setOf(TiempoRealStomp.DISPONIBILIDAD, TiempoRealStomp.RESERVAS_PROPIAS), conexion.ultima().destinos.keys)
        assertTrue(canal.conectado.value)
    }

    @Test
    fun `dado un administrador, entonces escucha todas las reservas y comprobantes, y los bloqueos`() = runTest {
        val (canal, _) = canal()
        sesion.value = admin
        canal.aLaVista(true)
        runCurrent()

        assertEquals(
            setOf(TiempoRealStomp.ADMINISTRACION_RESERVAS, TiempoRealStomp.DISPONIBILIDAD),
            conexion.ultima().destinos.keys,
        )
    }

    @Test
    fun `dados mensajes del servidor, entonces los convierte en cambios y descarta los que no entiende`() = runTest {
        val (canal, recibidos) = canal()
        sesion.value = cliente
        canal.aLaVista(true)
        runCurrent()

        conexion.ultima().enviar(TiempoRealStomp.DISPONIBILIDAD, """{"canchaId":1,"fecha":"2026-12-15"}""")
        conexion.ultima().enviar(TiempoRealStomp.RESERVAS_PROPIAS, "no es json")
        conexion.ultima().enviar(
            TiempoRealStomp.RESERVAS_PROPIAS,
            """{"reservaId":9,"canchaId":2,"fecha":"2026-12-16","estado":"PAGADA"}""",
        )
        runCurrent()

        assertEquals(
            listOf(
                CambioEnVivo.Disponibilidad(1, LocalDate.of(2026, 12, 15)),
                CambioEnVivo.Reserva(9, 2, LocalDate.of(2026, 12, 16), "PAGADA"),
            ),
            recibidos,
        )
    }

    @Test
    fun `dada la app conectada, cuando pasa a segundo plano o se cierra la sesión, entonces cierra la conexión`() = runTest {
        val (canal, _) = canal()
        sesion.value = cliente
        canal.aLaVista(true)
        runCurrent()

        canal.aLaVista(false)
        runCurrent()
        assertTrue(conexion.ultima().cerrada)
        assertFalse(canal.conectado.value)

        canal.aLaVista(true)
        runCurrent()
        sesion.value = null
        runCurrent()
        assertTrue(conexion.ultima().cerrada)
        assertEquals(2, conexion.abiertas.size)
    }

    @Test
    fun `dada una conexión que se cae, entonces reintenta a los 3 segundos y avisa que reconectó`() = runTest {
        val (canal, recibidos) = canal()
        sesion.value = cliente
        canal.aLaVista(true)
        runCurrent()

        conexion.ultima().caer()
        runCurrent()
        assertFalse(canal.conectado.value)
        advanceTimeBy(2_900)
        assertEquals(1, conexion.abiertas.size)

        advanceTimeBy(200)
        runCurrent()

        assertEquals(2, conexion.abiertas.size)
        assertTrue(canal.conectado.value)
        assertEquals(listOf(CambioEnVivo.Reconectado), recibidos)
    }

    @Test
    fun `dado el backend sin responder, entonces espera cada vez más entre intentos`() = runTest {
        val (canal, _) = canal()
        conexion.fallar = true
        sesion.value = cliente
        canal.aLaVista(true)
        runCurrent()
        assertEquals(1, conexion.intentos)

        advanceTimeBy(3_001)
        assertEquals(2, conexion.intentos)
        advanceTimeBy(6_001)
        assertEquals(3, conexion.intentos)
        advanceTimeBy(12_001)
        assertEquals(4, conexion.intentos)
    }

    @Test
    fun `dada la URL de la API, entonces el tiempo real usa el mismo servidor en ws o wss`() {
        assertEquals("ws://10.0.2.2:8080/ws", TiempoRealStomp.urlTiempoReal("http://10.0.2.2:8080/api/v1/".toHttpUrl()))
        assertEquals("wss://api.canchapp.example/ws", TiempoRealStomp.urlTiempoReal("https://api.canchapp.example/api/v1/".toHttpUrl()))
    }

    @Test
    fun `dado un bloqueo de todo el complejo, entonces llega como disponibilidad sin cancha`() {
        assertEquals(
            CambioEnVivo.Disponibilidad(null, LocalDate.of(2026, 12, 20)),
            TiempoRealStomp.interpretar(TiempoRealStomp.DISPONIBILIDAD, """{"canchaId":null,"fecha":"2026-12-20"}"""),
        )
    }

    @Test
    fun `dado un destino desconocido o un mensaje incompleto, entonces no hay cambio`() {
        assertNull(TiempoRealStomp.interpretar(TiempoRealStomp.ADMINISTRACION_RESERVAS, """{"reservaId":1}"""))
    }

    private class ConexionFalsa : ConexionStomp {
        val abiertas = mutableListOf<SesionFalsa>()
        var intentos = 0
        var fallar = false

        fun ultima() = abiertas.last()

        override suspend fun conectar(url: String, token: String): SesionStomp {
            intentos++
            if (fallar) throw IOException("sin red")
            return SesionFalsa(url, token).also { abiertas += it }
        }
    }

    private class SesionFalsa(val url: String, val token: String) : SesionStomp {
        val destinos = mutableMapOf<String, MutableSharedFlow<String>>()
        private val caida = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        var cerrada = false

        override fun suscribir(destino: String): Flow<String> {
            val mensajes = destinos.getOrPut(destino) { MutableSharedFlow(extraBufferCapacity = 8) }
            return channelFlow {
                launch { caida.collect { close(IOException("conexión cortada")) } }
                mensajes.collect { send(it) }
            }
        }

        override suspend fun cerrar() {
            cerrada = true
        }

        fun enviar(destino: String, texto: String) {
            destinos.getValue(destino).tryEmit(texto)
        }

        fun caer() {
            caida.tryEmit(Unit)
        }
    }
}
