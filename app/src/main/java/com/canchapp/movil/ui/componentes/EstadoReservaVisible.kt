package com.canchapp.movil.ui.componentes

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.canchapp.movil.R
import com.canchapp.movil.ui.theme.Violeta
import com.canchapp.movil.ui.theme.Naranja
import com.canchapp.movil.ui.theme.Rojo
import com.canchapp.movil.ui.theme.TextoSuave
import com.canchapp.movil.ui.theme.Verde

/**
 * Cómo se ve el estado de una reserva: siempre con texto y color, nunca solo color (AGENTS.md §6). La
 * paleta es la institucional, igual en la app y en el panel web.
 */
data class EstadoReservaVisible(@StringRes val texto: Int, val color: Color)

/** @param estado el `estado` que manda el backend, por ejemplo `PENDIENTE_COMPROBANTE` */
fun estadoReservaVisible(estado: String): EstadoReservaVisible = when (estado) {
    "PENDIENTE_COMPROBANTE" -> EstadoReservaVisible(R.string.estado_pendiente_comprobante, Naranja)
    "EN_VERIFICACION" -> EstadoReservaVisible(R.string.estado_en_verificacion, Violeta)
    "CONFIRMADA" -> EstadoReservaVisible(R.string.estado_confirmada, Verde)
    "POR_CERRAR" -> EstadoReservaVisible(R.string.estado_por_cerrar, Naranja)
    "PAGADA" -> EstadoReservaVisible(R.string.estado_pagada, Verde)
    "COMPLETADA" -> EstadoReservaVisible(R.string.estado_completada, TextoSuave)
    "EXPIRADA" -> EstadoReservaVisible(R.string.estado_expirada, Rojo)
    "RECHAZADA" -> EstadoReservaVisible(R.string.estado_rechazada, Rojo)
    "NO_ASISTIO" -> EstadoReservaVisible(R.string.estado_no_asistio, Rojo)
    "CANCELADA" -> EstadoReservaVisible(R.string.estado_cancelada, TextoSuave)
    else -> EstadoReservaVisible(R.string.estado_desconocido, TextoSuave)
}
