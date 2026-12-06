package com.canchapp.movil.core.red

import okhttp3.Interceptor
import okhttp3.Response
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * La hora del backend, no la del celular.
 *
 * Un celular puede tener la fecha o la hora mal puestas (un emulador con el reloj atrasado, un cliente
 * que la cambió a mano). Si la app usara ese reloj, el contador del comprobante o «hoy» saldrían mal. Por
 * eso cada respuesta del backend actualiza la diferencia entre su hora (cabecera `Date`) y la del
 * celular, y la app toma «ahora» y «hoy» de aquí.
 *
 * La cabecera `Date` tiene precisión de un segundo: suficiente para un contador de minutos.
 */
object RelojServidor {

    /** La zona del complejo (AGENTS.md §6): «hoy» es el día en Calceta, no en la zona del celular. */
    val ZONA_COMPLEJO: ZoneId = ZoneId.of("America/Guayaquil")

    /** El reloj del celular. Se reemplaza en las pruebas. */
    internal var relojCelular: () -> Long = System::currentTimeMillis

    /** Hora del backend menos hora del celular; 0 hasta la primera respuesta. */
    @Volatile
    var desfase: Duration = Duration.ZERO
        private set

    fun ahora(): Instant = Instant.ofEpochMilli(relojCelular()).plus(desfase)

    // atZone(...).toLocalDate() y no LocalDate.ofInstant, que pide Android 14 (minSdk 26).
    fun hoy(): LocalDate = ahora().atZone(ZONA_COMPLEJO).toLocalDate()

    /**
     * @param horaServidor la cabecera `Date` de una respuesta
     * @param recibidaEn cuándo llegó esa respuesta, en el reloj del celular
     */
    fun registrar(horaServidor: Instant, recibidaEn: Long) {
        desfase = Duration.between(Instant.ofEpochMilli(recibidaEn), horaServidor)
    }

    /** Para las pruebas: vuelve al reloj del celular sin desfase. */
    internal fun reiniciar() {
        relojCelular = System::currentTimeMillis
        desfase = Duration.ZERO
    }
}

/** Toma la hora del backend de cada respuesta para [RelojServidor]. */
class InterceptorRelojServidor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val respuesta = chain.proceed(chain.request())
        respuesta.headers.getDate("Date")?.let { fecha ->
            RelojServidor.registrar(fecha.toInstant(), respuesta.receivedResponseAtMillis)
        }
        return respuesta
    }
}
