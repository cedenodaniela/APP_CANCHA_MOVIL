package com.canchapp.movil.core.tiemporeal

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import okhttp3.OkHttpClient
import org.hildan.krossbow.stomp.StompClient
import org.hildan.krossbow.stomp.config.HeartBeat
import org.hildan.krossbow.stomp.subscribeText
import org.hildan.krossbow.websocket.okhttp.OkHttpWebSocketClient
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/** Abre una conexión STOMP. Existe para probar [TiempoRealStomp] sin red. */
interface ConexionStomp {
    /** @throws Exception si el servidor no responde o rechaza el token */
    suspend fun conectar(url: String, token: String): SesionStomp
}

/** Una conexión STOMP abierta. */
interface SesionStomp {
    /** Los mensajes de ese destino, como texto JSON. Termina con error si la conexión se cae. */
    fun suscribir(destino: String): Flow<String>

    suspend fun cerrar()
}

/**
 * [ConexionStomp] con Krossbow sobre el OkHttp de la API.
 *
 * Se eligió Krossbow porque es un cliente STOMP para Kotlin con corrutinas y `Flow`, usa el mismo
 * OkHttp que ya trae la app y maneja los latidos de STOMP. Escribir el protocolo a mano obligaría a
 * mantener el manejo de tramas y latidos.
 */
class ConexionKrossbow @Inject constructor(http: OkHttpClient) : ConexionStomp {

    // Sin límite de lectura: la conexión queda abierta y los latidos de STOMP vigilan que siga viva.
    private val cliente = StompClient(OkHttpWebSocketClient(http.newBuilder().readTimeout(0, TimeUnit.SECONDS).build())) {
        heartBeat = HeartBeat(minSendPeriod = LATIDO, expectedPeriod = LATIDO)
    }

    override suspend fun conectar(url: String, token: String): SesionStomp {
        val sesion = cliente.connect(url, customStompConnectHeaders = mapOf("Authorization" to "Bearer $token"))
        return object : SesionStomp {
            override fun suscribir(destino: String): Flow<String> = flow { emitAll(sesion.subscribeText(destino)) }

            override suspend fun cerrar() = sesion.disconnect()
        }
    }

    private companion object {
        /** El backend late cada 10 s. */
        val LATIDO = 10.seconds
    }
}
