package com.canchapp.movil.ui.theme

import androidx.compose.ui.graphics.Color

// Paleta institucional (app_cancha/AGENTS.md §6), tomada de los colores del logotipo: el negro del
// balón, el verde de «Canch», el verde claro de «App» y las curvas celestes. Es la misma del panel web,
// para que un estado se vea igual en los dos clientes. Cada par de texto y fondo cumple contraste
// 4.5:1 o más (RNF-05); el más bajo es el naranja sobre blanco, 4.97:1.

// --- Marca

/** Negro azulado: barras superiores, cabeceras de los menús y texto (15.3:1 con blanco). */
val NegroAzulado = Color(0xFF1B2635)

/** Verde árbol: botones de acción y estados que salieron bien (6.5:1 con blanco). */
val VerdeArbol = Color(0xFF1F6B3B)

/** Verde tierno: lo que la persona eligió, por ejemplo los bloques de la grilla. */
val VerdeTierno = Color(0xFFD6F0CB)

/** Texto sobre [VerdeTierno] (7.5:1). */
val VerdeOscuro = Color(0xFF1F5130)

/** Celeste: chips y contenedores suaves. */
val Celeste = Color(0xFFCBE9F7)

// --- Estados (siempre con texto además del color)

/** Verde: estados «Pagada» y «Confirmada», y avisos de éxito. Es el verde árbol de la marca. */
val Verde = VerdeArbol

/** Violeta: estado «En verificación». No es azul, para no confundirse con el celeste de la marca. */
val Violeta = Color(0xFF5A3EA6)

/** Naranja: estados pendientes («Pendiente de comprobante»). */
val Naranja = Color(0xFFB4541A)

/** Rojo: errores y estados «Rechazada», «Expirada» y «No asistió». */
val Rojo = Color(0xFFB42318)

// --- Superficies y texto

/** Fondo de la app: celeste muy claro. */
val Fondo = Color(0xFFF1F8FC)

val Superficie = Color(0xFFFFFFFF)
val Borde = Color(0xFFD3E2EC)
val Texto = NegroAzulado
val TextoSuave = Color(0xFF4C5A6B)

/** Fondos suaves de los avisos (con icono y texto, nunca solo color). */
val FondoError = Color(0xFFFDECEA)
val FondoExito = Color(0xFFE3F3DC)
