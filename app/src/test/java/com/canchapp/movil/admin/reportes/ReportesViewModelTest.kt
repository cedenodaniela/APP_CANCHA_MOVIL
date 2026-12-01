package com.canchapp.movil.admin.reportes

import com.canchapp.movil.admin.reportes.data.ConteosDto
import com.canchapp.movil.admin.reportes.data.IngresosDto
import com.canchapp.movil.admin.reportes.data.OcupacionDto
import com.canchapp.movil.admin.reportes.data.ReporteDto
import com.canchapp.movil.admin.reportes.data.ReportesRepository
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/** RF-17 · Reportes: el ViewModel pide al backend el periodo elegido y muestra lo que responde. */
@OptIn(ExperimentalCoroutinesApi::class)
class ReportesViewModelTest {

    private val despachador = StandardTestDispatcher()
    private val repositorio = mockk<ReportesRepository>()
    private val hoy = LocalDate.of(2026, 3, 10)

    private fun reporte(desde: LocalDate, hasta: LocalDate) = ReporteDto(
        desde = desde.toString(),
        hasta = hasta.toString(),
        ocupacion = OcupacionDto("28.0", "5.0", "17.9"),
        ingresos = IngresosDto("30.00", "20.00", "50.00", "10.00"),
        reservas = ConteosDto(2, 1, "25.00", 1, 0, 1),
    )

    @Before
    fun preparar() = Dispatchers.setMain(despachador)

    @After
    fun limpiar() = Dispatchers.resetMain()

    @Test
    fun `dado el backend, cuando entra la pantalla, entonces pide la última semana sin fechas y toma hoy de la respuesta`() = runTest(despachador) {
        coEvery { repositorio.reporte(null, null) } returns Result.success(reporte(hoy.minusDays(6), hoy))

        val viewModel = ReportesViewModel(repositorio)
        advanceUntilIdle()

        assertEquals(hoy, viewModel.estado.value.hoy)
        assertEquals(Periodo.SIETE_DIAS, viewModel.estado.value.periodo)
        assertEquals("50.00", viewModel.estado.value.reporte?.ingresos?.cobrado)
    }

    @Test
    fun `dado hoy, cuando se elige el mes anterior, entonces pide del primer al último día de ese mes`() = runTest(despachador) {
        coEvery { repositorio.reporte(null, null) } returns Result.success(reporte(hoy.minusDays(6), hoy))
        val febrero = LocalDate.of(2026, 2, 1) to LocalDate.of(2026, 2, 28)
        coEvery { repositorio.reporte(febrero.first, febrero.second) } returns Result.success(reporte(febrero.first, febrero.second))
        val viewModel = ReportesViewModel(repositorio)
        advanceUntilIdle()

        viewModel.elegir(Periodo.MES_ANTERIOR)
        advanceUntilIdle()

        coVerify { repositorio.reporte(febrero.first, febrero.second) }
        assertEquals(Periodo.MES_ANTERIOR, viewModel.estado.value.periodo)
        assertEquals("2026-02-28", viewModel.estado.value.reporte?.hasta)
    }

    @Test
    fun `dado hoy, cuando se calculan los periodos, entonces cubren hoy, 7 días y el mes en curso`() {
        assertEquals(hoy to hoy, ReportesViewModel.rango(Periodo.HOY, hoy))
        assertEquals(LocalDate.of(2026, 3, 4) to hoy, ReportesViewModel.rango(Periodo.SIETE_DIAS, hoy))
        assertEquals(LocalDate.of(2026, 3, 1) to hoy, ReportesViewModel.rango(Periodo.ESTE_MES, hoy))
    }

    @Test
    fun `dado un error de red, cuando entra la pantalla, entonces muestra el error y reintentar vuelve a pedir`() = runTest(despachador) {
        coEvery { repositorio.reporte(null, null) } returns Result.failure(IOException("sin red"))
        val viewModel = ReportesViewModel(repositorio)
        advanceUntilIdle()
        assertNotNull(viewModel.estado.value.error)

        // Sin «hoy» todavía, elegir otro periodo no hace nada; reintentar sí.
        viewModel.elegir(Periodo.HOY)
        coEvery { repositorio.reporte(null, null) } returns Result.success(reporte(hoy.minusDays(6), hoy))
        viewModel.recargar()
        advanceUntilIdle()

        assertNull(viewModel.estado.value.error)
        assertEquals(hoy, viewModel.estado.value.hoy)
    }
}
