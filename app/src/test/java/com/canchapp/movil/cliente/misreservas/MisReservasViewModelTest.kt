package com.canchapp.movil.cliente.misreservas

import com.canchapp.movil.cliente.reservar.data.DatosBancariosDto
import com.canchapp.movil.cliente.reservar.data.EstadosReserva
import com.canchapp.movil.cliente.reservar.data.MisReservasDto
import com.canchapp.movil.cliente.reservar.data.ReservaDetalleDto
import com.canchapp.movil.cliente.reservar.data.MovimientoSaldoDto
import com.canchapp.movil.cliente.reservar.data.ReservasRepository
import com.canchapp.movil.cliente.reservar.data.SaldoDto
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** RF-14 · Mis reservas: el ViewModel muestra las listas que manda el backend, en su orden. */
@OptIn(ExperimentalCoroutinesApi::class)
class MisReservasViewModelTest {

    private val despachador = StandardTestDispatcher()
    private val repositorio = mockk<ReservasRepository>()

    @Before
    fun preparar() {
        Dispatchers.setMain(despachador)
        coEvery { repositorio.saldo() } returns Result.success(SaldoDto("0.00"))
    }

    @After
    fun limpiar() = Dispatchers.resetMain()

    private fun reserva(id: Long, estado: String) = ReservaDetalleDto(
        id = id, canchaId = 1, cancha = "Cancha 1", fecha = "2026-11-29", inicio = "18:00", fin = "19:00", estado = estado,
        metodoPago = "TRANSFERENCIA", total = "25.00",
        datosBancarios = DatosBancariosDto("Banco Pichincha", "AHORROS", "2201234567", "Complejo Deportivo Calceta"),
    )

    @Test
    fun `dado el backend, cuando entra la pantalla, entonces muestra las próximas y no pide el historial todavía`() =
        runTest(despachador) {
            coEvery { repositorio.proximas() } returns Result.success(
                listOf(reserva(1, EstadosReserva.EN_VERIFICACION), reserva(2, EstadosReserva.PAGADA)),
            )

            val viewModel = MisReservasViewModel(repositorio)
            advanceUntilIdle()

            assertEquals(listOf(1L, 2L), viewModel.estado.value.proximas.reservas.map { it.id })
            assertFalse(viewModel.estado.value.historial.cargada)
            coVerify(exactly = 0) { repositorio.historial(any()) }
        }

    @Test
    fun `dado el historial con más páginas, cuando se abre y se pide más, entonces agrega la página siguiente`() =
        runTest(despachador) {
            coEvery { repositorio.proximas() } returns Result.success(emptyList())
            coEvery { repositorio.historial(0) } returns Result.success(
                MisReservasDto(listOf(reserva(5, EstadosReserva.COMPLETADA)), pagina = 0, hayMas = true),
            )
            coEvery { repositorio.historial(1) } returns Result.success(
                MisReservasDto(listOf(reserva(4, EstadosReserva.EXPIRADA)), pagina = 1, hayMas = false),
            )
            val viewModel = MisReservasViewModel(repositorio)
            advanceUntilIdle()

            viewModel.elegir(PestanaMisReservas.HISTORIAL)
            advanceUntilIdle()
            assertTrue(viewModel.estado.value.historial.hayMas)

            viewModel.cargarMas()
            advanceUntilIdle()

            val historial = viewModel.estado.value.historial
            assertEquals(listOf(5L, 4L), historial.reservas.map { it.id })
            assertFalse(historial.hayMas)
            assertEquals(PestanaMisReservas.HISTORIAL, viewModel.estado.value.pestana)
        }

    @Test
    fun `dado el historial ya cargado, cuando se vuelve a abrir la pestaña, entonces no lo pide otra vez`() =
        runTest(despachador) {
            coEvery { repositorio.proximas() } returns Result.success(emptyList())
            coEvery { repositorio.historial(0) } returns Result.success(MisReservasDto(emptyList()))
            val viewModel = MisReservasViewModel(repositorio)
            advanceUntilIdle()

            viewModel.elegir(PestanaMisReservas.HISTORIAL)
            advanceUntilIdle()
            viewModel.elegir(PestanaMisReservas.PROXIMAS)
            viewModel.elegir(PestanaMisReservas.HISTORIAL)
            advanceUntilIdle()

            coVerify(exactly = 1) { repositorio.historial(0) }
        }

    @Test
    fun `dado que se volvió de pagar, cuando se recarga, entonces pide de nuevo las listas ya cargadas`() =
        runTest(despachador) {
            coEvery { repositorio.proximas() } returns Result.success(listOf(reserva(1, EstadosReserva.PENDIENTE_COMPROBANTE))) andThen
                Result.success(listOf(reserva(1, EstadosReserva.EN_VERIFICACION)))
            coEvery { repositorio.historial(0) } returns Result.success(MisReservasDto(emptyList()))
            val viewModel = MisReservasViewModel(repositorio)
            advanceUntilIdle()
            viewModel.elegir(PestanaMisReservas.HISTORIAL)
            advanceUntilIdle()

            viewModel.recargar()
            advanceUntilIdle()

            assertEquals(EstadosReserva.EN_VERIFICACION, viewModel.estado.value.proximas.reservas.single().estado)
            coVerify(exactly = 2) { repositorio.historial(0) }
        }

    @Test
    fun `dado un error de red, cuando entra la pantalla, entonces lo muestra y reintentar vuelve a pedir`() =
        runTest(despachador) {
            coEvery { repositorio.proximas() } returns Result.failure(IOException("sin red")) andThen Result.success(emptyList())
            val viewModel = MisReservasViewModel(repositorio)
            advanceUntilIdle()
            assertEquals(MensajeError.SinConexion, viewModel.estado.value.proximas.error)

            viewModel.reintentar()
            advanceUntilIdle()

            assertEquals(null, viewModel.estado.value.proximas.error)
            assertTrue(viewModel.estado.value.proximas.cargada)
        }

    @Test
    fun `dado un saldo a favor, cuando entra la pantalla, entonces lo muestra con sus movimientos (RF-12)`() = runTest(despachador) {
        coEvery { repositorio.proximas() } returns Result.success(emptyList())
        coEvery { repositorio.saldo() } returns Result.success(
            SaldoDto("25.00", listOf(MovimientoSaldoDto("CANCELACION", true, "25.00", "2026-11-28T15:00:00Z", 9))),
        )

        val viewModel = MisReservasViewModel(repositorio)
        advanceUntilIdle()
        viewModel.elegir(PestanaMisReservas.SALDO)

        assertEquals("25.00", viewModel.estado.value.saldo.saldo?.saldo)
        assertEquals(1, viewModel.estado.value.saldo.saldo?.movimientos?.size)
        assertEquals(PestanaMisReservas.SALDO, viewModel.estado.value.pestana)
        coVerify(exactly = 0) { repositorio.historial(any()) }
    }
}
