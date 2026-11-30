package com.canchapp.movil.cliente.reservar

import com.canchapp.movil.cliente.reservar.data.CotizacionDto
import com.canchapp.movil.cliente.reservar.data.ReservaDto
import com.canchapp.movil.cliente.reservar.data.ReservasRepository
import com.canchapp.movil.cliente.reservar.data.SolicitudReservaDto
import com.canchapp.movil.core.red.MensajeError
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
import okhttp3.MediaType.Companion.toMediaType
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

/** RF-07 · Confirmar la reserva: el ViewModel muestra la cotización del backend y crea la reserva. */
@OptIn(ExperimentalCoroutinesApi::class)
class ConfirmarReservaViewModelTest {

    private val despachador = StandardTestDispatcher()
    private val repositorio = mockk<ReservasRepository>()

    private val solicitud = SolicitudReservaDto(1, "2026-11-28", listOf("17:30", "18:00"))
    private val cotizacion = CotizacionDto(1, "Cancha 1", "2026-11-28", "17:30", "18:30", "TRANSFERENCIA", "22.50", 15)
    private val creada = ReservaDto(9, 1, "Cancha 1", "2026-11-28", "17:30", "18:30", "PENDIENTE_COMPROBANTE",
        "TRANSFERENCIA", "22.50", "2026-11-28T22:45:00Z")

    @Before
    fun preparar() = Dispatchers.setMain(despachador)

    @After
    fun limpiar() = Dispatchers.resetMain()

    private fun errorDelServidor(estado: Int, codigo: String, mensaje: String) = HttpException(
        Response.error<Any>(estado, """{"codigo":"$codigo","mensaje":"$mensaje"}""".toResponseBody("application/json".toMediaType())),
    )

    private fun iniciado(): ConfirmarReservaViewModel = ConfirmarReservaViewModel(repositorio).also {
        it.iniciar(solicitud.canchaId, solicitud.fecha, solicitud.bloques)
    }

    @Test
    fun `dados los bloques elegidos, cuando entra la pantalla, entonces muestra el total que calcula el backend`() = runTest(despachador) {
        coEvery { repositorio.cotizar(solicitud) } returns Result.success(cotizacion)

        val viewModel = iniciado()
        advanceUntilIdle()

        assertFalse(viewModel.estado.value.cargando)
        assertEquals("22.50", viewModel.estado.value.cotizacion?.total)
    }

    @Test
    fun `dada la cotización, cuando se gira la pantalla, entonces no se vuelve a cotizar`() = runTest(despachador) {
        coEvery { repositorio.cotizar(solicitud) } returns Result.success(cotizacion)

        val viewModel = iniciado()
        advanceUntilIdle()
        viewModel.iniciar(solicitud.canchaId, solicitud.fecha, solicitud.bloques)
        advanceUntilIdle()

        coVerify(exactly = 1) { repositorio.cotizar(any()) }
    }

    @Test
    fun `dada la cotización, cuando se reserva, entonces queda la reserva creada`() = runTest(despachador) {
        coEvery { repositorio.cotizar(solicitud) } returns Result.success(cotizacion)
        coEvery { repositorio.reservar(solicitud) } returns Result.success(creada)
        val viewModel = iniciado()
        advanceUntilIdle()

        viewModel.reservar()
        assertTrue(viewModel.estado.value.reservando)
        advanceUntilIdle()

        assertEquals(creada, viewModel.estado.value.creada)
        assertFalse(viewModel.estado.value.reservando)
    }

    @Test
    fun `dado que otro cliente tomó el horario, cuando se reserva, entonces se ofrece elegir otro`() = runTest(despachador) {
        coEvery { repositorio.cotizar(solicitud) } returns Result.success(cotizacion)
        coEvery { repositorio.reservar(solicitud) } returns Result.failure(
            errorDelServidor(409, CODIGO_HORARIO_OCUPADO, "Este horario ya fue reservado. Elige otro."),
        )
        val viewModel = iniciado()
        advanceUntilIdle()

        viewModel.reservar()
        advanceUntilIdle()

        val estado = viewModel.estado.value
        assertEquals(
            MensajeError.DelServidor(CODIGO_HORARIO_OCUPADO, "Este horario ya fue reservado. Elige otro."),
            estado.errorReserva,
        )
        assertTrue(estado.horarioPerdido)
        assertNull(estado.creada)
    }

    @Test
    fun `dado un solo bloque, cuando se cotiza, entonces muestra el motivo que manda el backend`() = runTest(despachador) {
        coEvery { repositorio.cotizar(solicitud) } returns Result.failure(
            errorDelServidor(400, "RESERVA_INVALIDA", "La reserva mínima es de 1 hora: elige al menos 2 bloques."),
        )

        val viewModel = iniciado()
        advanceUntilIdle()

        assertEquals(
            MensajeError.DelServidor("RESERVA_INVALIDA", "La reserva mínima es de 1 hora: elige al menos 2 bloques."),
            viewModel.estado.value.error,
        )
        assertFalse(viewModel.estado.value.horarioPerdido)
    }

    @Test
    fun `dada una reserva creada, cuando se toca Reservar otra vez, entonces no se crea una segunda`() = runTest(despachador) {
        coEvery { repositorio.cotizar(solicitud) } returns Result.success(cotizacion)
        coEvery { repositorio.reservar(solicitud) } returns Result.success(creada)
        val viewModel = iniciado()
        advanceUntilIdle()

        viewModel.reservar()
        viewModel.reservar()
        advanceUntilIdle()
        viewModel.reservar()
        advanceUntilIdle()

        coVerify(exactly = 1) { repositorio.reservar(any()) }
    }
}
