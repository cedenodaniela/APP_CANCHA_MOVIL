package com.canchapp.movil.core.tiemporeal

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import java.time.LocalDate

/**
 * Un aviso del tiempo real (RNF-14). Solo dice qué cambió: la pantalla vuelve a pedir sus datos a la
 * API, que es la que aplica permisos y reglas.
 */
sealed interface CambioEnVivo {

    /**
     * Cambió el horario de ese día: alguien reservó, pagó o liberó un bloque, o el administrador creó o
     * quitó un bloqueo. [canchaId] es `null` si el bloqueo es de todo el complejo.
     */
    data class Disponibilidad(val canchaId: Long?, val fecha: LocalDate) : CambioEnVivo

    /**
     * Una reserva se creó o cambió de estado. El cliente recibe solo las suyas; el administrador, todas
     * (también cuando se sube, aprueba o rechaza un comprobante).
     */
    data class Reserva(val reservaId: Long, val canchaId: Long, val fecha: LocalDate, val estado: String) : CambioEnVivo

    /** Se recuperó la conexión: mientras estuvo caída pudo perderse algún aviso, así que conviene recargar. */
    data object Reconectado : CambioEnVivo
}

/** Lo que las pantallas necesitan del tiempo real. Existe para probar los ViewModels sin conexión. */
interface CanalTiempoReal {
    val cambios: Flow<CambioEnVivo>
}

/** Sin tiempo real: el valor por omisión de los ViewModels en las pruebas que no lo usan. */
object SinTiempoReal : CanalTiempoReal {
    override val cambios: Flow<CambioEnVivo> = emptyFlow()
}
