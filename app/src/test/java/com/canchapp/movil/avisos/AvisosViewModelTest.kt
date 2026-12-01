package com.canchapp.movil.avisos

import com.canchapp.movil.avisos.data.AvisoDto
import com.canchapp.movil.avisos.data.AvisosApi
import com.canchapp.movil.avisos.data.AvisosRepository
import com.canchapp.movil.avisos.data.NoLeidosDto
import com.canchapp.movil.avisos.data.PaginaAvisosDto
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** RF-16 · Avisos: lista por páginas, marcar como leídos y la insignia de no leídos. */
@OptIn(ExperimentalCoroutinesApi::class)
class AvisosViewModelTest {

    private val despachador = StandardTestDispatcher()
    private val api = mockk<AvisosApi>(relaxUnitFun = true)
    private val repositorio = AvisosRepository(api)

    private fun aviso(id: Long, leido: Boolean = false) =
        AvisoDto(id, "PAGO_APROBADO", "Pago aprobado", "Tu reserva quedó pagada.", 9, "2026-11-28T20:05:00Z", leido)

    @Before
    fun preparar() = Dispatchers.setMain(despachador)

    @After
    fun limpiar() = Dispatchers.resetMain()

    @Test
    fun `dados 3 avisos y una página de 2, cuando entra y pide más, entonces junta las páginas sin repetir`() = runTest(despachador) {
        coEvery { api.avisos(0, 20) } returns PaginaAvisosDto(listOf(aviso(3), aviso(2)), 0, 20, total = 3, noLeidos = 2)
        coEvery { api.avisos(1, 20) } returns PaginaAvisosDto(listOf(aviso(2), aviso(1, leido = true)), 1, 20, total = 3, noLeidos = 2)

        val viewModel = AvisosViewModel(repositorio)
        advanceUntilIdle()
        assertTrue(viewModel.estado.value.hayMas)
        assertEquals(2L, repositorio.noLeidos.value)

        viewModel.cargarMas()
        advanceUntilIdle()

        assertEquals(listOf(3L, 2L, 1L), viewModel.estado.value.avisos.map { it.id })
        assertFalse(viewModel.estado.value.hayMas)
    }

    @Test
    fun `dado un aviso sin leer, cuando se abre, entonces queda leído y baja la insignia`() = runTest(despachador) {
        coEvery { api.avisos(0, 20) } returns PaginaAvisosDto(listOf(aviso(3), aviso(2)), 0, 20, total = 2, noLeidos = 2)
        val viewModel = AvisosViewModel(repositorio)
        advanceUntilIdle()

        viewModel.marcarLeido(viewModel.estado.value.avisos.first())
        advanceUntilIdle()

        coVerify { api.marcarLeido(3) }
        assertTrue(viewModel.estado.value.avisos.first().leido)
        assertEquals(1L, viewModel.estado.value.noLeidos)
        assertEquals(1L, repositorio.noLeidos.value)
    }

    @Test
    fun `dado un error al marcar, cuando se abre, entonces vuelve a quedar sin leer y se avisa`() = runTest(despachador) {
        coEvery { api.avisos(0, 20) } returns PaginaAvisosDto(listOf(aviso(3)), 0, 20, total = 1, noLeidos = 1)
        coEvery { api.marcarLeido(3) } throws IOException("sin red")
        val viewModel = AvisosViewModel(repositorio)
        advanceUntilIdle()

        viewModel.marcarLeido(viewModel.estado.value.avisos.first())
        advanceUntilIdle()

        assertFalse(viewModel.estado.value.avisos.first().leido)
        assertNotNull(viewModel.estado.value.errorAccion)
    }

    @Test
    fun `dados avisos sin leer, cuando se marcan todos, entonces la insignia queda en cero`() = runTest(despachador) {
        coEvery { api.avisos(0, 20) } returns PaginaAvisosDto(listOf(aviso(3), aviso(2)), 0, 20, total = 2, noLeidos = 2)
        val viewModel = AvisosViewModel(repositorio)
        advanceUntilIdle()

        viewModel.marcarTodosLeidos()
        advanceUntilIdle()

        coVerify { api.marcarTodosLeidos() }
        assertTrue(viewModel.estado.value.avisos.all { it.leido })
        assertEquals(0L, repositorio.noLeidos.value)
    }

    @Test
    fun `dada la insignia, cuando se actualiza y luego se cierra sesión, entonces toma el valor del backend y vuelve a cero`() = runTest(despachador) {
        coEvery { api.noLeidos() } returns NoLeidosDto(5)

        repositorio.actualizarNoLeidos()
        assertEquals(5L, repositorio.noLeidos.value)

        repositorio.olvidar()
        assertEquals(0L, repositorio.noLeidos.value)
    }

    @Test
    fun `dados avisos en pantalla, cuando falla deslizar para actualizar, entonces la lista sigue y se avisa arriba`() = runTest(despachador) {
        coEvery { api.avisos(0, 20) } returns PaginaAvisosDto(listOf(aviso(3)), 0, 20, total = 1, noLeidos = 1)
        val viewModel = AvisosViewModel(repositorio)
        advanceUntilIdle()
        coEvery { api.avisos(0, 20) } throws IOException("sin red")

        viewModel.refrescar()
        advanceUntilIdle()

        assertEquals(listOf(3L), viewModel.estado.value.avisos.map { it.id })
        assertFalse(viewModel.estado.value.refrescando)
        assertNotNull(viewModel.estado.value.errorAccion)
        assertEquals(null, viewModel.estado.value.error)
    }
}
