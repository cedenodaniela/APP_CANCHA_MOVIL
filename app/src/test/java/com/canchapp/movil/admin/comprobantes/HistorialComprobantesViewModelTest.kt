package com.canchapp.movil.admin.comprobantes

import com.canchapp.movil.admin.comprobantes.data.ComprobanteHistorialDto
import com.canchapp.movil.admin.comprobantes.data.ComprobantesRepository
import com.canchapp.movil.admin.comprobantes.data.FiltroHistorial
import com.canchapp.movil.admin.comprobantes.data.PaginaComprobantesDto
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** RF-09 · Historial de comprobantes: filtros, páginas y detalle solo para ver. */
@OptIn(ExperimentalCoroutinesApi::class)
class HistorialComprobantesViewModelTest {

    private val despachador = StandardTestDispatcher()
    private val repositorio = mockk<ComprobantesRepository>()

    private fun comprobante(id: Long, resultado: String?) = ComprobanteHistorialDto(
        id, "Ana Mera", "0991234567", "Cancha 1", "2026-12-05", "18:00", "19:00", "25.00", "25.00",
        if (resultado == "RECHAZADO") "RECHAZADA" else "PAGADA", "2026-12-05T20:00:00Z", resultado,
        "2026-12-05T20:10:00Z", "Daniela Cedeño", if (resultado == "RECHAZADO") "El monto no coincide" else null,
    )

    @Before
    fun preparar() = Dispatchers.setMain(despachador)

    @After
    fun limpiar() = Dispatchers.resetMain()

    @Test
    fun `dado el historial, cuando entra la pestaña, entonces pide todos y sabe si hay mas paginas`() = runTest(despachador) {
        coEvery { repositorio.historial(FiltroHistorial.TODOS, 0) } returns
            Result.success(PaginaComprobantesDto(listOf(comprobante(3, "APROBADO"), comprobante(2, "RECHAZADO")), 0, 20, total = 3))
        coEvery { repositorio.historial(FiltroHistorial.TODOS, 1) } returns
            Result.success(PaginaComprobantesDto(listOf(comprobante(1, "APROBADO")), 1, 20, total = 3))

        val viewModel = HistorialComprobantesViewModel(repositorio)
        advanceUntilIdle()
        assertTrue(viewModel.estado.value.hayMas)

        viewModel.cargarMas()
        advanceUntilIdle()

        assertEquals(listOf(3L, 2L, 1L), viewModel.estado.value.comprobantes.map { it.reservaId })
        assertFalse(viewModel.estado.value.hayMas)
    }

    @Test
    fun `dado el historial, cuando se elige rechazados, entonces pide ese filtro desde la primera pagina`() = runTest(despachador) {
        coEvery { repositorio.historial(FiltroHistorial.TODOS, 0) } returns
            Result.success(PaginaComprobantesDto(listOf(comprobante(3, "APROBADO")), 0, 20, total = 1))
        coEvery { repositorio.historial(FiltroHistorial.RECHAZADOS, 0) } returns
            Result.success(PaginaComprobantesDto(listOf(comprobante(2, "RECHAZADO")), 0, 20, total = 1))
        val viewModel = HistorialComprobantesViewModel(repositorio)
        advanceUntilIdle()

        viewModel.elegir(FiltroHistorial.RECHAZADOS)
        advanceUntilIdle()

        coVerify { repositorio.historial(FiltroHistorial.RECHAZADOS, 0) }
        assertEquals(FiltroHistorial.RECHAZADOS, viewModel.estado.value.filtro)
        assertEquals("El monto no coincide", viewModel.estado.value.comprobantes.single().motivoRechazo)
    }

    @Test
    fun `dado un comprobante, cuando se abre y se cierra, entonces se muestra y se oculta su detalle`() = runTest(despachador) {
        coEvery { repositorio.historial(FiltroHistorial.TODOS, 0) } returns
            Result.success(PaginaComprobantesDto(listOf(comprobante(3, "APROBADO")), 0, 20, total = 1))
        val viewModel = HistorialComprobantesViewModel(repositorio)
        advanceUntilIdle()

        viewModel.abrir(viewModel.estado.value.comprobantes.single())
        assertEquals(3L, viewModel.estado.value.seleccionado?.reservaId)
        viewModel.cerrar()
        assertNull(viewModel.estado.value.seleccionado)
    }

    @Test
    fun `dado un error de red, cuando entra la pestaña, entonces muestra el error`() = runTest(despachador) {
        coEvery { repositorio.historial(FiltroHistorial.TODOS, 0) } returns Result.failure(IOException("sin red"))

        val viewModel = HistorialComprobantesViewModel(repositorio)
        advanceUntilIdle()

        assertNotNull(viewModel.estado.value.error)
        assertFalse(viewModel.estado.value.cargando)
    }
}
