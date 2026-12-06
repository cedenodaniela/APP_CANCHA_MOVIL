package com.canchapp.movil.core.red

import com.canchapp.movil.cliente.pago.tiempoRestante
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** La app toma «ahora» y «hoy» del backend, aunque el celular tenga la fecha mal. */
class RelojServidorTest {

    /** El emulador de las pruebas: martes 24 de noviembre a las 22:40 en Calceta. */
    private val celular = Instant.parse("2026-11-25T03:40:00Z")

    /** La hora real del backend: sábado 5 de diciembre a las 21:47 en Calceta. */
    private val servidor = Instant.parse("2026-12-06T02:47:00Z")

    @After
    fun limpiar() = RelojServidor.reiniciar()

    @Test
    fun `dado un celular atrasado 11 dias, cuando llega una respuesta del backend, entonces ahora y hoy son los del backend`() {
        RelojServidor.relojCelular = { celular.toEpochMilli() }

        RelojServidor.registrar(servidor, celular.toEpochMilli())

        assertEquals(servidor, RelojServidor.ahora())
        assertEquals(LocalDate.of(2026, 12, 5), RelojServidor.hoy())
    }

    @Test
    fun `dado el desfase, cuando pasa el tiempo en el celular, entonces la hora del backend avanza igual`() {
        var ahoraCelular = celular.toEpochMilli()
        RelojServidor.relojCelular = { ahoraCelular }
        RelojServidor.registrar(servidor, ahoraCelular)

        ahoraCelular += 90_000

        assertEquals(servidor.plusSeconds(90), RelojServidor.ahora())
    }

    @Test
    fun `dada una respuesta con cabecera Date, cuando pasa por el interceptor, entonces se registra la hora del backend`() {
        RelojServidor.relojCelular = { celular.toEpochMilli() }
        val fecha = DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.ofInstant(servidor, ZoneOffset.UTC))
        MockWebServer().use { backend ->
            backend.enqueue(MockResponse.Builder().addHeader("Date", fecha).body("{}").build())
            backend.start()
            val cliente = OkHttpClient.Builder().addInterceptor(InterceptorRelojServidor()).build()

            cliente.newCall(Request.Builder().url(backend.url("/")).build()).execute().close()
        }

        // El desfase se mide contra el reloj real del celular de la prueba: solo se comprueba el día.
        assertEquals(LocalDate.of(2026, 12, 5), LocalDate.ofInstant(Instant.now().plus(RelojServidor.desfase), RelojServidor.ZONA_COMPLEJO))
    }

    @Test
    fun `dado el tiempo que falta, cuando se muestra, entonces usa minutos y segundos o horas si pasa de una`() {
        assertEquals("14:32", tiempoRestante(Duration.ofMinutes(14).plusSeconds(32)))
        assertEquals("00:05", tiempoRestante(Duration.ofSeconds(5)))
        assertEquals("1:05:20", tiempoRestante(Duration.ofHours(1).plusMinutes(5).plusSeconds(20)))
        assertEquals("00:00", tiempoRestante(Duration.ofSeconds(-30)))
    }
}
