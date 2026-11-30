package com.canchapp.movil.admin.agenda

import com.canchapp.movil.admin.agenda.data.AgendaDto
import com.canchapp.movil.admin.agenda.data.AgendaRepository
import com.canchapp.movil.admin.agenda.data.CanchaAgendaDto
import com.canchapp.movil.admin.agenda.data.ReservaAgendaDto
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/** RF-15 · Agenda del día: el ViewModel muestra la agenda del backend y cambia de día. */
@OptIn(ExperimentalCoroutinesApi::class)
class AgendaViewModelTest {

    private val despachador = StandardTestDispatcher()
    private val repositorio = mockk<AgendaRepository>()
    private val hoy = LocalDate.of(2026, 11, 28)

    private val reserva = ReservaAgendaDto(9, "18:00", "19:00", "CONFIRMADA", "EFECTIVO", "25.00", "Ana Mera", "0991234567")

    private fun agenda(fecha: LocalDate) = AgendaDto(fecha.toString(), listOf(CanchaAgendaDto(1, "Cancha 1", reservas = listOf(reserva))))

    @Before
    fun preparar() = Dispatchers.setMain(despachador)

    @After
    fun limpiar() = Dispatchers.resetMain()

    @Test
    fun `dado el backend, cuando entra la pantalla, entonces pide la agenda de hoy y toma la fecha que responde`() = runTest(despachador) {
        coEvery { repositorio.agenda(null) } returns Result.success(agenda(hoy))

        val viewModel = AgendaViewModel(repositorio)
        advanceUntilIdle()

        assertEquals(hoy, viewModel.estado.value.fecha)
        assertEquals(1, viewModel.estado.value.agenda?.canchas?.single()?.reservas?.size)
    }

    @Test
    fun `dada la agenda de hoy, cuando se pasa al día siguiente y al anterior, entonces pide esas fechas`() = runTest(despachador) {
        coEvery { repositorio.agenda(null) } returns Result.success(agenda(hoy))
        coEvery { repositorio.agenda(hoy.plusDays(1)) } returns Result.success(agenda(hoy.plusDays(1)))
        coEvery { repositorio.agenda(hoy) } returns Result.success(agenda(hoy))
        val viewModel = AgendaViewModel(repositorio)
        advanceUntilIdle()

        viewModel.diaSiguiente()
        advanceUntilIdle()
        assertEquals(hoy.plusDays(1), viewModel.estado.value.fecha)

        viewModel.diaAnterior()
        advanceUntilIdle()
        assertEquals(hoy, viewModel.estado.value.fecha)
        coVerify { repositorio.agenda(hoy.plusDays(1)) }
        coVerify { repositorio.agenda(hoy) }
    }

    @Test
    fun `dada una reserva, cuando se abre y se cierra, entonces se muestra y se oculta su detalle`() = runTest(despachador) {
        coEvery { repositorio.agenda(null) } returns Result.success(agenda(hoy))
        val viewModel = AgendaViewModel(repositorio)
        advanceUntilIdle()

        viewModel.abrir(reserva)
        assertEquals(reserva, viewModel.estado.value.seleccionada)
        viewModel.cerrar()
        assertNull(viewModel.estado.value.seleccionada)
    }

    @Test
    fun `dado un error de red, cuando entra la pantalla, entonces lo muestra y actualizar vuelve a pedir`() = runTest(despachador) {
        coEvery { repositorio.agenda(null) } returns Result.failure(IOException("sin red")) andThen Result.success(agenda(hoy))
        val viewModel = AgendaViewModel(repositorio)
        advanceUntilIdle()
        assertEquals(MensajeError.SinConexion, viewModel.estado.value.error)

        viewModel.recargar()
        advanceUntilIdle()

        assertNull(viewModel.estado.value.error)
        assertEquals(hoy, viewModel.estado.value.fecha)
    }
}
