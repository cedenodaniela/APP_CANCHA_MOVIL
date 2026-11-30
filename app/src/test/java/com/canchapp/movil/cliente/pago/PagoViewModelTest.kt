package com.canchapp.movil.cliente.pago

import android.net.Uri
import com.canchapp.movil.cliente.reservar.data.CancelacionDto
import com.canchapp.movil.cliente.reservar.data.ComprobanteSubidoDto
import com.canchapp.movil.cliente.reservar.data.DatosBancariosDto
import com.canchapp.movil.cliente.reservar.data.EstadosReserva
import com.canchapp.movil.cliente.reservar.data.ReservaDetalleDto
import com.canchapp.movil.cliente.reservar.data.ReservasRepository
import com.canchapp.movil.core.imagenes.PreparadorFoto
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

/** RF-08 · Pago por transferencia: el ViewModel muestra la reserva del backend y envía el comprobante. */
@OptIn(ExperimentalCoroutinesApi::class)
class PagoViewModelTest {

    private val despachador = StandardTestDispatcher()
    private val repositorio = mockk<ReservasRepository>()
    private val preparador = mockk<PreparadorFoto>()
    private val foto = mockk<Uri>()
    private val jpg = byteArrayOf(1, 2, 3)

    private val pendiente = ReservaDetalleDto(
        id = 9, canchaId = 1, cancha = "Cancha 1", fecha = "2026-11-29", inicio = "18:00", fin = "19:00",
        estado = EstadosReserva.PENDIENTE_COMPROBANTE, metodoPago = "TRANSFERENCIA", total = "25.00",
        venceComprobanteEn = "2026-11-28T15:15:00Z",
        datosBancarios = DatosBancariosDto("Banco Pichincha", "AHORROS", "2201234567", "Complejo Deportivo Calceta"),
    )

    @Before
    fun preparar() = Dispatchers.setMain(despachador)

    @After
    fun limpiar() = Dispatchers.resetMain()

    private fun iniciado() = PagoViewModel(repositorio, preparador).also { it.iniciar(9) }

    @Test
    fun `dada una reserva pendiente, cuando entra la pantalla, entonces muestra los datos bancarios y la hora límite del backend`() =
        runTest(despachador) {
            coEvery { repositorio.detalle(9) } returns Result.success(pendiente)

            val viewModel = iniciado()
            advanceUntilIdle()

            assertFalse(viewModel.estado.value.cargando)
            assertEquals("2201234567", viewModel.estado.value.reserva?.datosBancarios?.numeroCuenta)
            assertEquals("2026-11-28T15:15:00Z", viewModel.estado.value.reserva?.venceComprobanteEn)
        }

    @Test
    fun `dada una reserva pendiente sin foto, cuando se mira el botón, entonces no se puede enviar`() = runTest(despachador) {
        coEvery { repositorio.detalle(9) } returns Result.success(pendiente)
        val viewModel = iniciado()
        advanceUntilIdle()

        assertFalse(viewModel.estado.value.puedeEnviar)
        viewModel.elegirFoto(foto)
        assertTrue(viewModel.estado.value.puedeEnviar)
    }

    @Test
    fun `dada una foto, cuando se envía, entonces la reserva queda en verificación`() = runTest(despachador) {
        coEvery { repositorio.detalle(9) } returns Result.success(pendiente)
        coEvery { preparador.preparar(foto) } returns jpg
        coEvery { repositorio.subirComprobante(9, jpg) } returns
            Result.success(ComprobanteSubidoDto(9, EstadosReserva.EN_VERIFICACION))
        val viewModel = iniciado()
        advanceUntilIdle()

        viewModel.elegirFoto(foto)
        viewModel.enviar()
        assertTrue(viewModel.estado.value.enviando)
        advanceUntilIdle()

        assertEquals(EstadosReserva.EN_VERIFICACION, viewModel.estado.value.reserva?.estado)
        assertNull(viewModel.estado.value.foto)
        assertFalse(viewModel.estado.value.puedeEnviar)
    }

    @Test
    fun `dada una foto que no se puede leer, cuando se envía, entonces se pide otra sin llamar al backend`() =
        runTest(despachador) {
            coEvery { repositorio.detalle(9) } returns Result.success(pendiente)
            coEvery { preparador.preparar(foto) } returns null
            val viewModel = iniciado()
            advanceUntilIdle()

            viewModel.elegirFoto(foto)
            viewModel.enviar()
            advanceUntilIdle()

            assertTrue(viewModel.estado.value.fotoIlegible)
            coVerify(exactly = 0) { repositorio.subirComprobante(any(), any()) }
        }

    @Test
    fun `dado que el plazo terminó, cuando se envía, entonces muestra el mensaje y recarga la reserva ya expirada`() =
        runTest(despachador) {
            coEvery { repositorio.detalle(9) } returns Result.success(pendiente) andThen
                Result.success(pendiente.copy(estado = EstadosReserva.EXPIRADA))
            coEvery { preparador.preparar(foto) } returns jpg
            coEvery { repositorio.subirComprobante(9, jpg) } returns Result.failure(
                HttpException(
                    Response.error<Any>(
                        409,
                        """{"codigo":"PLAZO_VENCIDO","mensaje":"El tiempo para subir el comprobante terminó y el horario se liberó. Elige otro horario."}"""
                            .toResponseBody("application/json".toMediaType()),
                    ),
                ),
            )
            val viewModel = iniciado()
            advanceUntilIdle()

            viewModel.elegirFoto(foto)
            viewModel.enviar()
            advanceUntilIdle()

            assertEquals(CODIGO_PLAZO_VENCIDO, (viewModel.estado.value.errorEnvio as MensajeError.DelServidor).codigo)
            assertEquals(EstadosReserva.EXPIRADA, viewModel.estado.value.reserva?.estado)
        }

    @Test
    fun `dada la reserva, cuando se gira la pantalla, entonces no se vuelve a pedir`() = runTest(despachador) {
        coEvery { repositorio.detalle(9) } returns Result.success(pendiente)
        val viewModel = iniciado()
        advanceUntilIdle()

        viewModel.iniciar(9)
        advanceUntilIdle()

        coVerify(exactly = 1) { repositorio.detalle(9) }
    }

    @Test
    fun `dada una reserva pagada cancelable, cuando se cancela, entonces muestra el saldo acreditado y recarga la reserva (RF-12)`() =
        runTest(despachador) {
            val pagada = pendiente.copy(estado = EstadosReserva.PAGADA, cancelable = true, saldoAlCancelar = "25.00")
            coEvery { repositorio.detalle(9) } returns Result.success(pagada) andThen
                Result.success(pagada.copy(estado = EstadosReserva.CANCELADA, cancelable = false))
            coEvery { repositorio.cancelar(9) } returns Result.success(CancelacionDto(9, "CANCELADA", "25.00", "25.00"))
            val viewModel = iniciado()
            advanceUntilIdle()

            viewModel.cancelar()
            advanceUntilIdle()

            assertEquals("25.00", viewModel.estado.value.cancelacion?.saldoAcreditado)
            assertEquals(EstadosReserva.CANCELADA, viewModel.estado.value.reserva?.estado)
        }

    @Test
    fun `dada una reserva en verificación, cuando se intenta cancelar, entonces muestra el mensaje del backend (RN-11)`() =
        runTest(despachador) {
            coEvery { repositorio.detalle(9) } returns Result.success(pendiente.copy(estado = EstadosReserva.EN_VERIFICACION))
            coEvery { repositorio.cancelar(9) } returns Result.failure(
                HttpException(Response.error<Any>(409,
                    """{"codigo":"RESERVA_EN_VERIFICACION","mensaje":"Tu pago está en verificación y la reserva no se puede cancelar todavía."}"""
                        .toResponseBody("application/json".toMediaType()))),
            )
            val viewModel = iniciado()
            advanceUntilIdle()

            viewModel.cancelar()
            advanceUntilIdle()

            assertEquals("RESERVA_EN_VERIFICACION", (viewModel.estado.value.errorCancelacion as MensajeError.DelServidor).codigo)
            assertNull(viewModel.estado.value.cancelacion)
        }
}
