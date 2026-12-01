package com.canchapp.movil.core.red

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Recarga al volver a una pantalla: no se repite si la pantalla acaba de cargar. */
class MarcaDeCargaTest {

    private var ahora = 10_000L
    private val marca = MarcaDeCarga(minimoMs = 2_000, reloj = { ahora })

    @Test
    fun `dada una pantalla que nunca cargó, cuando vuelve a verse, entonces se recarga`() {
        assertFalse(marca.reciente())
    }

    @Test
    fun `dada una carga, cuando la pantalla vuelve a verse antes de 2 segundos, entonces no se recarga y después sí`() {
        marca.marcar()
        ahora += 1_999
        assertTrue(marca.reciente())
        ahora += 1
        assertFalse(marca.reciente())
    }
}
