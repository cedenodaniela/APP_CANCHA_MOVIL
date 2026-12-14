package com.canchapp.movil.ui.componentes

import com.canchapp.movil.R
import com.canchapp.movil.admin.agenda.data.ReservaAgendaDto
import com.canchapp.movil.core.red.ModuloRed
import com.canchapp.movil.ui.theme.Naranja
import kotlinx.serialization.decodeFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** DERCAS 0.8 · El estado «Por cerrar» y las acciones que el backend permite en la agenda (RF-10). */
class EstadoReservaVisibleTest {

    @Test
    fun `dada una reserva por cerrar, entonces se ve con texto y en naranja, como las pendientes`() {
        val visible = estadoReservaVisible("POR_CERRAR")

        assertEquals(R.string.estado_por_cerrar, visible.texto)
        assertEquals(Naranja, visible.color)
    }

    @Test
    fun `dada la agenda del backend, entonces la app lee si se puede cobrar y si ya se puede marcar «No asistió»`() {
        val json = ModuloRed.json()
        val r = json.decodeFromString<ReservaAgendaDto>(
            """{"id":9,"inicio":"18:00","fin":"19:00","estado":"POR_CERRAR","metodoPago":"EFECTIVO","total":"25.00",
               "cliente":"Ana Mera","telefono":null,"montoAPagar":"25.00","cobrable":true,"inasistenciaMarcable":true}""",
        )

        assertTrue(r.cobrable)
        assertTrue(r.inasistenciaMarcable)
    }

    @Test
    fun `dada una agenda sin las banderas, entonces no ofrece cobrar ni marcar «No asistió»`() {
        val r = ModuloRed.json().decodeFromString<ReservaAgendaDto>(
            """{"id":9,"inicio":"18:00","fin":"19:00","estado":"PAGADA","metodoPago":"TRANSFERENCIA","total":"25.00","cliente":"Ana"}""",
        )

        assertFalse(r.cobrable)
        assertFalse(r.inasistenciaMarcable)
    }
}
