package com.canchapp.movil.perfil

import com.canchapp.movil.core.red.MensajeError
import com.canchapp.movil.core.sesion.SesionRepository
import com.canchapp.movil.perfil.data.ClientePerfilDto
import com.canchapp.movil.perfil.data.PagoEfectivoDto
import com.canchapp.movil.perfil.data.PerfilDto
import com.canchapp.movil.perfil.data.PerfilRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** RF-24 · Mi perfil. */
@OptIn(ExperimentalCoroutinesApi::class)
class PerfilViewModelTest {

    private val despachador = StandardTestDispatcher()
    private val repositorio = mockk<PerfilRepository>()
    private val sesion = mockk<SesionRepository>(relaxed = true)

    private val ana = PerfilDto(
        id = 7, nombre = "Ana", apellido = "Pérez", email = "ana@correo.com", telefono = "0991111111",
        rol = "CLIENTE", cuentaCreadaEl = "2026-11-01",
        cliente = ClientePerfilDto("12.50", 1, PagoEfectivoDto(false, "Por una inasistencia anterior, solo transferencia.")),
    )

    @Before
    fun preparar() = Dispatchers.setMain(despachador)

    @After
    fun limpiar() = Dispatchers.resetMain()

    private fun crear() = PerfilViewModel(repositorio, sesion)

    @Test
    fun `dado el perfil del backend, cuando abre la pantalla, entonces lo muestra tal cual`() = runTest(despachador) {
        coEvery { repositorio.consultar() } returns Result.success(ana)

        val viewModel = crear()
        assertTrue(viewModel.estado.value.cargando)
        advanceUntilIdle()

        assertFalse(viewModel.estado.value.cargando)
        assertEquals(ana, viewModel.estado.value.perfil)
        assertFalse(viewModel.estado.value.editando)
    }

    @Test
    fun `dado que no hay conexion, cuando abre la pantalla, entonces ofrece reintentar`() = runTest(despachador) {
        coEvery { repositorio.consultar() } returns Result.failure(IOException()) andThen Result.success(ana)

        val viewModel = crear()
        advanceUntilIdle()
        assertEquals(MensajeError.SinConexion, viewModel.estado.value.errorCarga)

        viewModel.cargar()
        advanceUntilIdle()
        assertNull(viewModel.estado.value.errorCarga)
        assertEquals(ana, viewModel.estado.value.perfil)
    }

    @Test
    fun `dados datos nuevos, cuando guarda, entonces muestra lo guardado y actualiza el nombre del menu`() = runTest(despachador) {
        coEvery { repositorio.consultar() } returns Result.success(ana)
        val guardado = ana.copy(nombre = "Ana María", telefono = null)
        coEvery { repositorio.actualizar("Ana María", "Pérez", "") } returns Result.success(guardado)
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.empezarEdicion()
        assertEquals(FormularioPerfil("Ana", "Pérez", "0991111111"), viewModel.estado.value.formulario)
        viewModel.editar { copy(nombre = "Ana María", telefono = "") }
        viewModel.guardar()
        advanceUntilIdle()

        val e = viewModel.estado.value
        assertFalse(e.editando)
        assertTrue(e.guardado)
        assertEquals(guardado, e.perfil)
        coVerify { sesion.actualizarNombre("Ana María") }
    }

    @Test
    fun `dado un apellido vacio, cuando guarda, entonces se queda editando con el motivo del backend`() = runTest(despachador) {
        coEvery { repositorio.consultar() } returns Result.success(ana)
        val cuerpo = """{"codigo":"DATOS_INVALIDOS","mensaje":"El campo apellido es obligatorio."}""".toResponseBody()
        coEvery { repositorio.actualizar(any(), any(), any()) } returns Result.failure(HttpException(Response.error<Any>(400, cuerpo)))
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.empezarEdicion()
        viewModel.editar { copy(apellido = "") }
        viewModel.guardar()
        advanceUntilIdle()

        val e = viewModel.estado.value
        assertTrue(e.editando)
        assertEquals(MensajeError.DelServidor("DATOS_INVALIDOS", "El campo apellido es obligatorio."), e.error)
        assertEquals(ana, e.perfil)
        coVerify(exactly = 0) { sesion.actualizarNombre(any()) }
    }

    @Test
    fun `dada una edicion, cuando cancela, entonces vuelve a los datos sin guardar nada`() = runTest(despachador) {
        coEvery { repositorio.consultar() } returns Result.success(ana)
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.empezarEdicion()
        viewModel.editar { copy(nombre = "Otra") }
        viewModel.cancelarEdicion()

        assertFalse(viewModel.estado.value.editando)
        assertEquals("Ana", viewModel.estado.value.perfil?.nombre)
        coVerify(exactly = 0) { repositorio.actualizar(any(), any(), any()) }
    }
}
