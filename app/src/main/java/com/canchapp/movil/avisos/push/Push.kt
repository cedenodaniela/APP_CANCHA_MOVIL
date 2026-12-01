package com.canchapp.movil.avisos.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.util.Log
import com.canchapp.movil.BuildConfig
import com.canchapp.movil.R
import com.canchapp.movil.avisos.data.AvisosRepository
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Notificaciones push con Firebase Cloud Messaging (RF-16).
 *
 * Firebase se inicia a mano con los datos de `local.properties` (canchapp.firebase.*), que no se versiona:
 * así no hace falta `google-services.json` en el repositorio. Sin esos datos la app funciona igual, sin
 * push: los avisos se ven en la pantalla «Avisos».
 */
object Push {

    /** Canal de Android para los avisos; el backend lo nombra en cada mensaje. */
    const val CANAL = "avisos"
    private const val ETIQUETA = "CanchAppPush"

    /** `true` si Firebase quedó configurado al abrir la app. */
    @Volatile
    var activo: Boolean = false
        private set

    fun iniciar(contexto: Context) {
        crearCanal(contexto)
        val opciones = opciones() ?: return
        activo = runCatching {
            if (FirebaseApp.getApps(contexto).isEmpty()) FirebaseApp.initializeApp(contexto, opciones)
            true
        }.onFailure { Log.w(ETIQUETA, "No se pudo iniciar Firebase: ${it.message}") }.getOrDefault(false)
    }

    private fun opciones(): FirebaseOptions? {
        val appId = BuildConfig.FIREBASE_APP_ID
        val apiKey = BuildConfig.FIREBASE_API_KEY
        val proyecto = BuildConfig.FIREBASE_PROJECT_ID
        val remitente = BuildConfig.FIREBASE_SENDER_ID
        if (listOf(appId, apiKey, proyecto, remitente).any { it.isBlank() }) return null
        return FirebaseOptions.Builder()
            .setApplicationId(appId)
            .setApiKey(apiKey)
            .setProjectId(proyecto)
            .setGcmSenderId(remitente)
            .build()
    }

    /** minSdk 26: los canales siempre existen. */
    private fun crearCanal(contexto: Context) {
        val canal = NotificationChannel(CANAL, contexto.getString(R.string.canal_avisos), NotificationManager.IMPORTANCE_HIGH)
            .apply { description = contexto.getString(R.string.canal_avisos_descripcion) }
        contexto.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }
}

/**
 * Registra este celular en el backend para recibir los push del usuario con sesión, y lo quita al cerrar
 * sesión (RF-16). Todo es «mejor esfuerzo»: si falla, la app sigue y los avisos se ven en «Avisos».
 */
@Singleton
class RegistroPush @Inject constructor(
    private val avisos: AvisosRepository,
) {

    suspend fun registrar(token: String? = null) {
        if (!Push.activo) return
        val actual = token ?: tokenFcm() ?: return
        avisos.registrarDispositivo(actual)
    }

    suspend fun darDeBaja() {
        if (!Push.activo) return
        tokenFcm()?.let { avisos.eliminarDispositivo(it) }
    }

    private suspend fun tokenFcm(): String? = suspendCancellableCoroutine { continuacion ->
        runCatching {
            FirebaseMessaging.getInstance().token.addOnCompleteListener { tarea ->
                continuacion.resume(if (tarea.isSuccessful) tarea.result else null)
            }
        }.onFailure { continuacion.resume(null) }
    }
}
