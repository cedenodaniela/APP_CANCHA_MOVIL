package com.canchapp.movil.admin.agenda

import com.canchapp.movil.admin.agenda.data.AgendaDto
import com.canchapp.movil.admin.agenda.data.AgendaRepository
import com.canchapp.movil.admin.agenda.data.CanchaAgendaDto
import com.canchapp.movil.admin.agenda.data.EfectivoDto
import com.canchapp.movil.admin.agenda.data.ReservaAgendaDto
import com.canchapp.movil.core.red.MensajeError
import com.canchapp.movil.core.tiemporeal.CambioEnVivo
import com.canchapp.movil.core.tiemporeal.CanalTiempoReal
import kotlinx.coroutines.flow.MutableSharedFlow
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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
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
    fun `dada la agenda de hoy, cuando cambia el horario de hoy, entonces la recarga sola, y si es de otro día no (RNF-14)`() = runTest(despachador) {
        val cambios = MutableSharedFlow<CambioEnVivo>(extraBufferCapacity = 4)
        val enVivo = object : CanalTiempoReal {
            override val cambios = cambios
        }
        coEvery { repositorio.agenda(null) } returns Result.success(agenda(hoy))
        coEvery { repositorio.agenda(hoy) } returns Result.success(agenda(hoy))
        val viewModel = AgendaViewModel(repositorio, enVivo)
        advanceUntilIdle()

        cambios.emit(CambioEnVivo.Disponibilidad(1, hoy.plusDays(1)))
        advanceUntilIdle()
        coVerify(exactly = 0) { repositorio.agenda(hoy) }

        // Una reserva o un bloqueo de todo el complejo hoy.
        cambios.emit(CambioEnVivo.Disponibilidad(null, hoy))
        advanceUntilIdle()
        coVerify(exactly = 1) { repositorio.agenda(hoy) }
        assertEquals(hoy, viewModel.estado.value.fecha)

        cambios.emit(CambioEnVivo.Reconectado)
        advanceUntilIdle()
        coVerify(exactly = 2) { repositorio.agenda(hoy) }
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

    @Test
    fun `dada una reserva en efectivo abierta, cuando se registra el pago, entonces se cierra, se avisa y se recarga la agenda (RF-10)`() =
        runTest(despachador) {
            coEvery { repositorio.agenda(null) } returns Result.success(agenda(hoy))
            coEvery { repositorio.agenda(hoy) } returns Result.success(agenda(hoy))
            coEvery { repositorio.registrarPago(9) } returns Result.success(EfectivoDto(9, "PAGADA"))
            val viewModel = AgendaViewModel(repositorio)
            advanceUntilIdle()

            viewModel.abrir(reserva)
            viewModel.registrarPago()
            advanceUntilIdle()

            assertNull(viewModel.estado.value.seleccionada)
            assertEquals(Cobro.PAGO, viewModel.estado.value.ultimoCobro)
            coVerify { repositorio.agenda(hoy) }
        }

    @Test
    fun `dado que la reserva ya no está confirmada, cuando se marca la inasistencia, entonces muestra el mensaje del backend`() =
        runTest(despachador) {
            coEvery { repositorio.agenda(null) } returns Result.success(agenda(hoy))
            coEvery { repositorio.marcarInasistencia(9) } returns Result.failure(
                HttpException(Response.error<Any>(409,
                    """{"codigo":"TRANSICION_INVALIDA","mensaje":"No se puede marcar la inasistencia de una reserva en estado PAGADA."}"""
                        .toResponseBody("application/json".toMediaType()))),
            )
            val viewModel = AgendaViewModel(repositorio)
            advanceUntilIdle()

            viewModel.abrir(reserva)
            viewModel.marcarInasistencia()
            advanceUntilIdle()

            assertEquals("TRANSICION_INVALIDA", (viewModel.estado.value.errorCobro as MensajeError.DelServidor).codigo)
            assertEquals(reserva, viewModel.estado.value.seleccionada)
        }
}
