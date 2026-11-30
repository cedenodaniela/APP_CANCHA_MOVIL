package com.canchapp.movil.admin.comprobantes

import com.canchapp.movil.admin.comprobantes.data.ComprobantePendienteDto
import com.canchapp.movil.admin.comprobantes.data.ComprobantesRepository
import com.canchapp.movil.admin.comprobantes.data.VerificacionDto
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
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

/** RF-09 · Verificación de comprobantes: el ViewModel lista, aprueba y rechaza lo que dice el backend. */
@OptIn(ExperimentalCoroutinesApi::class)
class ComprobantesViewModelTest {

    private val despachador = StandardTestDispatcher()
    private val repositorio = mockk<ComprobantesRepository>()

    private val ana = ComprobantePendienteDto(9, "Ana Mera", "0991234567", 1, "Cancha 1", "2026-11-29", "18:00", "19:00",
        "25.00", "2026-11-28T15:10:00Z")
    private val luis = ana.copy(reservaId = 10, cliente = "Luis Zambrano")

    @Before
    fun preparar() = Dispatchers.setMain(despachador)

    @After
    fun limpiar() = Dispatchers.resetMain()

    private fun error409(codigo: String) = HttpException(
        Response.error<Any>(409, """{"codigo":"$codigo","mensaje":"Otra persona acaba de cambiar esta reserva."}"""
            .toResponseBody("application/json".toMediaType())),
    )

    @Test
    fun `dado el backend, cuando entra la pantalla, entonces muestra los pendientes en el orden que manda`() = runTest(despachador) {
        coEvery { repositorio.pendientes() } returns Result.success(listOf(ana, luis))

        val viewModel = ComprobantesViewModel(repositorio)
        advanceUntilIdle()

        assertFalse(viewModel.estado.value.cargando)
        assertEquals(listOf(9L, 10L), viewModel.estado.value.pendientes.map { it.reservaId })
    }

    @Test
    fun `dado un comprobante abierto, cuando se aprueba, entonces sale de la lista y se avisa`() = runTest(despachador) {
        coEvery { repositorio.pendientes() } returns Result.success(listOf(ana, luis))
        coEvery { repositorio.aprobar(9) } returns Result.success(VerificacionDto(9, "PAGADA"))
        val viewModel = ComprobantesViewModel(repositorio)
        advanceUntilIdle()

        viewModel.abrir(ana)
        viewModel.aprobar()
        advanceUntilIdle()

        val estado = viewModel.estado.value
        assertNull(estado.seleccionado)
        assertEquals(Revision.APROBADO, estado.ultimaRevision)
        assertEquals(listOf(10L), estado.pendientes.map { it.reservaId })
    }

    @Test
    fun `dado un comprobante abierto, cuando se rechaza, entonces se envía el motivo sin espacios de más`() = runTest(despachador) {
        coEvery { repositorio.pendientes() } returns Result.success(listOf(ana))
        coEvery { repositorio.rechazar(9, "El monto no coincide") } returns Result.success(VerificacionDto(9, "RECHAZADA"))
        val viewModel = ComprobantesViewModel(repositorio)
        advanceUntilIdle()

        viewModel.abrir(ana)
        viewModel.rechazar("  El monto no coincide ")
        advanceUntilIdle()

        coVerify { repositorio.rechazar(9, "El monto no coincide") }
        assertEquals(Revision.RECHAZADO, viewModel.estado.value.ultimaRevision)
        assertEquals(emptyList<ComprobantePendienteDto>(), viewModel.estado.value.pendientes)
    }

    @Test
    fun `dado que otro administrador ya lo revisó, cuando se aprueba, entonces muestra el mensaje y recarga la lista`() =
        runTest(despachador) {
            coEvery { repositorio.pendientes() } returns Result.success(listOf(ana, luis)) andThen Result.success(listOf(luis))
            coEvery { repositorio.aprobar(9) } returns Result.failure(error409("RESERVA_MODIFICADA"))
            val viewModel = ComprobantesViewModel(repositorio)
            advanceUntilIdle()

            viewModel.abrir(ana)
            viewModel.aprobar()
            advanceUntilIdle()

            val estado = viewModel.estado.value
            assertEquals("RESERVA_MODIFICADA", (estado.errorRevision as MensajeError.DelServidor).codigo)
            assertEquals(listOf(10L), estado.pendientes.map { it.reservaId })
            // El que estaba abierto ya no está pendiente: se vuelve a la lista.
            assertNull(estado.seleccionado)
            coVerify(exactly = 2) { repositorio.pendientes() }
        }

    @Test
    fun `dado un comprobante abierto, cuando se toca Aprobar dos veces seguidas, entonces se envía una sola vez`() =
        runTest(despachador) {
            coEvery { repositorio.pendientes() } returns Result.success(listOf(ana))
            coEvery { repositorio.aprobar(9) } returns Result.success(VerificacionDto(9, "PAGADA"))
            val viewModel = ComprobantesViewModel(repositorio)
            advanceUntilIdle()

            viewModel.abrir(ana)
            viewModel.aprobar()
            viewModel.aprobar()
            advanceUntilIdle()

            coVerify(exactly = 1) { repositorio.aprobar(9) }
        }
}
