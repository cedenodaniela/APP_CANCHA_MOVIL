package com.canchapp.movil.perfil.data

import com.canchapp.movil.core.red.MensajeError
import com.canchapp.movil.core.red.aMensajeError
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.MediaType.Companion.toMediaType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.create

/** RF-24 · Contrato de `/api/v1/usuarios/me`. */
class PerfilRepositoryTest {

    private val servidor = MockWebServer()
    private lateinit var repositorio: PerfilRepository

    @Before
    fun preparar() {
        servidor.start()
        // Misma configuración que core/red/ModuloRed.
        val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }
        val api = Retrofit.Builder()
            .baseUrl(servidor.url("/api/v1/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create<PerfilApi>()
        repositorio = PerfilRepository(api)
    }

    @After
    fun cerrar() = servidor.close()

    @Test
    fun `dado un cliente, cuando consulta su perfil, entonces lee su saldo y su pago en efectivo`() = runTest {
        servidor.enqueue(
            MockResponse.Builder().code(200).body(
                """{"id":7,"nombre":"Ana","apellido":"Pérez","email":"ana@correo.com","telefono":"0991111111",
                   "rol":"CLIENTE","cuentaCreadaEl":"2026-11-01",
                   "cliente":{"saldoFavor":"12.50","inasistencias":1,
                              "pagoEfectivo":{"permitido":false,"motivo":"Por una inasistencia anterior, solo transferencia."}}}""",
            ).build(),
        )

        val perfil = repositorio.consultar().getOrThrow()

        assertEquals("ana@correo.com", perfil.email)
        assertEquals("12.50", perfil.cliente?.saldoFavor)
        assertFalse(perfil.cliente!!.pagoEfectivo.permitido)
        assertEquals("/api/v1/usuarios/me", servidor.takeRequest().url.encodedPath)
    }

    @Test
    fun `dado un administrador, cuando consulta su perfil, entonces no trae datos de cliente`() = runTest {
        servidor.enqueue(
            MockResponse.Builder().code(200).body(
                """{"id":1,"nombre":"Luis","apellido":"Mora","email":"admin@correo.com","telefono":null,
                   "rol":"ADMINISTRADOR","cuentaCreadaEl":"2026-11-01","cliente":null}""",
            ).build(),
        )

        val perfil = repositorio.consultar().getOrThrow()

        assertNull(perfil.telefono)
        assertNull(perfil.cliente)
    }

    @Test
    fun `dados datos nuevos, cuando guarda, entonces envia solo nombre, apellido y telefono por PATCH`() = runTest {
        servidor.enqueue(
            MockResponse.Builder().code(200).body(
                """{"id":7,"nombre":"Ana María","apellido":"Pérez","email":"ana@correo.com","telefono":"",
                   "rol":"CLIENTE","cuentaCreadaEl":"2026-11-01"}""",
            ).build(),
        )

        repositorio.actualizar(" Ana María ", "Pérez", "").getOrThrow()

        val solicitud = servidor.takeRequest()
        assertEquals("PATCH", solicitud.method)
        assertEquals("""{"nombre":"Ana María","apellido":"Pérez","telefono":""}""", solicitud.body?.utf8())
    }

    @Test
    fun `dada la contrasena actual incorrecta, cuando la cambia, entonces llega el motivo del backend`() = runTest {
        servidor.enqueue(
            MockResponse.Builder().code(400)
                .body("""{"codigo":"CONTRASENA_ACTUAL_INCORRECTA","mensaje":"La contraseña actual no es correcta."}""")
                .build(),
        )

        val resultado = repositorio.cambiarContrasena("otra", "nueva-1234")

        assertTrue(resultado.isFailure)
        assertEquals(
            MensajeError.DelServidor("CONTRASENA_ACTUAL_INCORRECTA", "La contraseña actual no es correcta."),
            resultado.exceptionOrNull()!!.aMensajeError(),
        )
        val solicitud = servidor.takeRequest()
        assertEquals("PUT", solicitud.method)
        assertEquals("/api/v1/usuarios/me/contrasena", solicitud.url.encodedPath)
    }

    @Test
    fun `dada la contrasena actual correcta, cuando la cambia, entonces recibe el token nuevo (DERCAS 0_8)`() = runTest {
        servidor.enqueue(
            MockResponse.Builder().code(200).addHeader("Content-Type", "application/json")
                .body("""{"token":"token-nuevo","expiraEn":"2026-12-15T10:00:00Z","usuario":{"id":7,"nombre":"Ana","rol":"CLIENTE"}}""")
                .build(),
        )

        val resultado = repositorio.cambiarContrasena("actual-123", "nueva-1234")

        assertTrue(resultado.isSuccess)
        assertEquals("token-nuevo", resultado.getOrThrow().token)
    }
}
