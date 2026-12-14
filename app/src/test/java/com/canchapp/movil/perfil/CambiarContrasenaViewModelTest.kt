package com.canchapp.movil.perfil

import com.canchapp.movil.core.red.MensajeError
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

/** RF-24 · Cambiar la contraseña desde Mi perfil. */
@OptIn(ExperimentalCoroutinesApi::class)
class CambiarContrasenaViewModelTest {

    private val despachador = StandardTestDispatcher()
    private val repositorio = mockk<PerfilRepository>()

    @Before
    fun preparar() = Dispatchers.setMain(despachador)

    @After
    fun limpiar() = Dispatchers.resetMain()

    private fun llenado(nueva: String = "nueva-1234", confirmacion: String = "nueva-1234") =
        CambiarContrasenaViewModel(repositorio).apply {
            cambiarActual("actual-123")
            cambiarNueva(nueva)
            cambiarConfirmacion(confirmacion)
        }

    @Test
    fun `dada una confirmacion distinta, cuando envia, entonces lo avisa sin llamar al backend`() = runTest(despachador) {
        val viewModel = llenado(confirmacion = "otra-1234")

        viewModel.enviar()
        advanceUntilIdle()

        assertTrue(viewModel.estado.value.noCoinciden)
        coVerify(exactly = 0) { repositorio.cambiarContrasena(any(), any()) }

        viewModel.cambiarConfirmacion("nueva-1234")
        assertFalse(viewModel.estado.value.noCoinciden)
    }

    @Test
    fun `dada la contrasena actual incorrecta, cuando envia, entonces muestra el motivo del backend`() = runTest(despachador) {
        val cuerpo = """{"codigo":"CONTRASENA_ACTUAL_INCORRECTA","mensaje":"La contraseña actual no es correcta."}""".toResponseBody()
        coEvery { repositorio.cambiarContrasena("actual-123", "nueva-1234") } returns
            Result.failure(HttpException(Response.error<Any>(400, cuerpo)))
        val viewModel = llenado()

        viewModel.enviar()
        advanceUntilIdle()

        val e = viewModel.estado.value
        assertEquals(MensajeError.DelServidor("CONTRASENA_ACTUAL_INCORRECTA", "La contraseña actual no es correcta."), e.error)
        assertFalse(e.enviando)
        assertFalse(e.cambiada)
    }

    @Test
    fun `dados datos correctos, cuando envia, entonces la cambia y olvida lo escrito`() = runTest(despachador) {
        coEvery { repositorio.cambiarContrasena("actual-123", "nueva-1234") } returns Result.success(Unit)
        val viewModel = llenado()

        viewModel.enviar()
        advanceUntilIdle()

        assertEquals(EstadoCambioContrasena(cambiada = true), viewModel.estado.value)
    }
}
