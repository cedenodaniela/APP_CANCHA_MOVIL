package com.canchapp.movil.avisos.push

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.canchapp.movil.MainActivity
import com.canchapp.movil.R
import com.canchapp.movil.avisos.data.AvisosRepository
import com.canchapp.movil.core.sesion.EstadoSesion
import com.canchapp.movil.core.sesion.SesionRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Recibe los push de Firebase Cloud Messaging (RF-16).
 *
 * Con la app cerrada o en segundo plano, Android muestra la notificación solo. Con la app abierta llega
 * aquí: se muestra igual y se actualiza la insignia de avisos.
 */
@AndroidEntryPoint
class ServicioPush : FirebaseMessagingService() {

    @Inject
    lateinit var registro: RegistroPush

    @Inject
    lateinit var avisos: AvisosRepository

    @Inject
    lateinit var sesiones: SesionRepository

    @Inject
    lateinit var alcance: CoroutineScope

    /** Firebase cambió el token de este celular: si hay sesión, se registra el nuevo. */
    override fun onNewToken(token: String) {
        if (sesiones.estado.value is EstadoSesion.Activa) {
            alcance.launch { registro.registrar(token) }
        }
    }

    override fun onMessageReceived(mensaje: RemoteMessage) {
        val titulo = mensaje.notification?.title ?: return
        val texto = mensaje.notification?.body.orEmpty()
        mostrar(titulo, texto, mensaje.data[EXTRA_TIPO])
        alcance.launch { avisos.actualizarNoLeidos() }
    }

    private fun mostrar(titulo: String, texto: String, tipo: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val abrir = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_TIPO, tipo ?: "")
        val alTocar = PendingIntent.getActivity(this, 0, abrir, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notificacion = NotificationCompat.Builder(this, Push.CANAL)
            .setSmallIcon(R.drawable.ic_campana)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(alTocar)
            .build()
        NotificationManagerCompat.from(this).notify(System.currentTimeMillis().toInt(), notificacion)
    }

    companion object {
        /** El tipo de aviso viaja en `data`; también lo trae el intent al tocar una notificación. */
        const val EXTRA_TIPO = "tipo"
    }
}
