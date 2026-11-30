package com.canchapp.movil.cliente.reservar

import com.canchapp.movil.cliente.reservar.data.BloqueDisponibleDto
import com.canchapp.movil.cliente.reservar.data.CanchaDisponibleDto
import com.canchapp.movil.cliente.reservar.data.DisponibilidadDto
import com.canchapp.movil.cliente.reservar.data.DisponibilidadRepository
import com.canchapp.movil.cliente.reservar.data.ReservasRepository
import com.canchapp.movil.core.red.MensajeError
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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
import java.time.LocalDate

/** RF-06 · Disponibilidad del cliente: el ViewModel muestra lo que manda el backend. */
@OptIn(ExperimentalCoroutinesApi::class)
class DisponibilidadViewModelTest {

    private val despachador = StandardTestDispatcher()
    private val repositorio = mockk<DisponibilidadRepository>()
    private val reservas = mockk<ReservasRepository>()

    private val hoy = LocalDate.of(2026, 11, 28)
    private val manana = hoy.plusDays(1)

    @Before
    fun preparar() {
        Dispatchers.setMain(despachador)
        coEvery { reservas.enCurso() } returns Result.success(emptyList())
    }

    @After
    fun limpiar() = Dispatchers.resetMain()

    private fun respuesta(fecha: LocalDate, vararg canchas: CanchaDisponibleDto) = DisponibilidadDto(
        fecha = fecha.toString(),
        fechasPermitidas = (0L..3L).map { hoy.plusDays(it).toString() },
        canchas = canchas.toList(),
    )

    private fun cancha(id: Long, vararg bloques: BloqueDisponibleDto) = CanchaDisponibleDto(id, "Cancha $id", bloques.toList())

    private val libre = BloqueDisponibleDto("10:00", "10:30", false, "10.00")
    private val ocupado = BloqueDisponibleDto("10:30", "11:00", true, "10.00")

    @Test
    fun `dado el backend, cuando entra la pantalla, entonces consulta hoy y muestra la primera cancha`() = runTest(despachador) {
        coEvery { repositorio.consultar(null) } returns Result.success(respuesta(hoy, cancha(1, libre), cancha(2)))

        val viewModel = DisponibilidadViewModel(repositorio, reservas)
        assertTrue(viewModel.estado.value.cargando)
        advanceUntilIdle()

        val estado = viewModel.estado.value
        assertFalse(estado.cargando)
        assertEquals(hoy, estado.fecha)
        assertEquals(4, estado.fechasPermitidas.size)
        assertEquals(1L, estado.cancha?.id)
        assertEquals(listOf(libre), estado.cancha?.bloques)
    }

    @Test
    fun `dadas dos canchas, cuando se cambia de cancha, entonces se muestra la otra sin volver a consultar`() = runTest(despachador) {
        coEvery { repositorio.consultar(null) } returns Result.success(respuesta(hoy, cancha(1, libre), cancha(2)))
        val viewModel = DisponibilidadViewModel(repositorio, reservas)
        advanceUntilIdle()

        viewModel.cambiarCancha(2)

        assertEquals(2L, viewModel.estado.value.cancha?.id)
        coVerify(exactly = 1) { repositorio.consultar(any()) }
    }

    @Test
    fun `dada la cancha 2 elegida, cuando se cambia la fecha, entonces se sigue viendo la cancha 2`() = runTest(despachador) {
        coEvery { repositorio.consultar(null) } returns Result.success(respuesta(hoy, cancha(1), cancha(2)))
        coEvery { repositorio.consultar(manana) } returns Result.success(respuesta(manana, cancha(1), cancha(2)))
        val viewModel = DisponibilidadViewModel(repositorio, reservas)
        advanceUntilIdle()

        viewModel.cambiarCancha(2)
        viewModel.cambiarFecha(manana)
        advanceUntilIdle()

        assertEquals(manana, viewModel.estado.value.fecha)
        assertEquals(2L, viewModel.estado.value.cancha?.id)
    }

    @Test
    fun `dado un error del backend, cuando se cambia la fecha, entonces muestra su mensaje y conserva las fechas`() =
        runTest(despachador) {
            coEvery { repositorio.consultar(null) } returns Result.success(respuesta(hoy, cancha(1)))
            coEvery { repositorio.consultar(manana) } returns Result.failure(
                HttpException(
                    Response.error<Any>(
                        400,
                        """{"codigo":"RESERVA_INVALIDA","mensaje":"Solo se puede consultar la disponibilidad de hoy hasta 3 días después."}"""
                            .toResponseBody("application/json".toMediaType()),
                    ),
                ),
            )
            val viewModel = DisponibilidadViewModel(repositorio, reservas)
            advanceUntilIdle()

            viewModel.cambiarFecha(manana)
            advanceUntilIdle()

            assertEquals(
                MensajeError.DelServidor("RESERVA_INVALIDA", "Solo se puede consultar la disponibilidad de hoy hasta 3 días después."),
                viewModel.estado.value.error,
            )
            assertEquals(4, viewModel.estado.value.fechasPermitidas.size)
        }

    @Test
    fun `dadas dos consultas seguidas, cuando la primera responde tarde, entonces gana la última fecha elegida`() =
        runTest(despachador) {
            val pasado = hoy.plusDays(2)
            coEvery { repositorio.consultar(null) } returns Result.success(respuesta(hoy, cancha(1)))
            coEvery { repositorio.consultar(manana) } coAnswers {
                delay(1_000)
                Result.success(respuesta(manana, cancha(1)))
            }
            coEvery { repositorio.consultar(pasado) } returns Result.success(respuesta(pasado, cancha(1)))
            val viewModel = DisponibilidadViewModel(repositorio, reservas)
            advanceUntilIdle()

            viewModel.cambiarFecha(manana)
            viewModel.cambiarFecha(pasado)
            advanceUntilIdle()

            assertEquals(pasado, viewModel.estado.value.fecha)
        }

    @Test
    fun `dado un bloque libre y uno ocupado, cuando se tocan, entonces solo se marca el libre`() = runTest(despachador) {
        coEvery { repositorio.consultar(null) } returns Result.success(respuesta(hoy, cancha(1, libre, ocupado)))
        val viewModel = DisponibilidadViewModel(repositorio, reservas)
        advanceUntilIdle()

        viewModel.alternarBloque(libre.inicio)
        viewModel.alternarBloque(ocupado.inicio)
        assertEquals(setOf(libre.inicio), viewModel.estado.value.seleccionados)

        viewModel.alternarBloque(libre.inicio)
        assertTrue(viewModel.estado.value.seleccionados.isEmpty())
    }

    @Test
    fun `dado un bloque marcado, cuando se cambia de cancha, entonces se desmarca`() = runTest(despachador) {
        coEvery { repositorio.consultar(null) } returns Result.success(respuesta(hoy, cancha(1, libre), cancha(2, libre)))
        val viewModel = DisponibilidadViewModel(repositorio, reservas)
        advanceUntilIdle()

        viewModel.alternarBloque(libre.inicio)
        viewModel.cambiarCancha(2)

        assertTrue(viewModel.estado.value.seleccionados.isEmpty())
    }

    @Test
    fun `dado un error en la primera consulta, cuando se reintenta, entonces vuelve a consultar hoy`() = runTest(despachador) {
        coEvery { repositorio.consultar(null) } returns Result.failure(java.io.IOException("sin red")) andThen
            Result.success(respuesta(hoy, cancha(1)))
        val viewModel = DisponibilidadViewModel(repositorio, reservas)
        advanceUntilIdle()
        assertTrue(viewModel.estado.value.error != null)

        viewModel.reintentar()
        advanceUntilIdle()

        assertNull(viewModel.estado.value.error)
        assertEquals(hoy, viewModel.estado.value.fecha)
    }
}
