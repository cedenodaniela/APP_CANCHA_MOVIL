package com.canchapp.movil.core.red

/**
 * Cómo se vuelve a pedir una pantalla al backend.
 *
 * - [COMPLETA]: la primera carga o «Reintentar». Muestra la carga y, si falla, el error en pantalla.
 * - [DESLIZAR]: el gesto de deslizar hacia abajo. Muestra el indicador del gesto y conserva lo que había.
 * - [SILENCIOSA]: al volver a la pantalla. No muestra nada; si falla (por ejemplo, sin red), se queda lo
 *   que había en lugar de tapar la pantalla con un error.
 */
enum class ModoCarga { COMPLETA, DESLIZAR, SILENCIOSA }

/**
 * Recuerda cuándo cargó una pantalla, para no volver a pedirla si acaba de hacerlo: abrir la pantalla y
 * girarla también cuentan como «volver a verla».
 *
 * @param minimoMs tiempo mínimo entre una carga y la recarga al volver
 */
class MarcaDeCarga(
    private val minimoMs: Long = 2_000,
    private val reloj: () -> Long = System::currentTimeMillis,
) {
    private var ultima: Long? = null

    fun marcar() {
        ultima = reloj()
    }

    /** `true` si cargó hace menos de [minimoMs]. */
    fun reciente(): Boolean = ultima?.let { reloj() - it < minimoMs } ?: false
}
