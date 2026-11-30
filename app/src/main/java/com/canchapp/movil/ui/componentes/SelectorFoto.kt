package com.canchapp.movil.ui.componentes

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File

/**
 * Cámara y galería para elegir una foto: la de una cancha (RF-04) o un comprobante (RF-08).
 *
 * - **Galería:** el Photo Picker del sistema, que no pide permisos.
 * - **Cámara:** `TakePicture` guarda en un archivo propio de la app, así que no hace falta el
 *   permiso `CAMERA`.
 */
class SelectorFoto internal constructor(
    val tomarFoto: () -> Unit,
    val elegirDeGaleria: () -> Unit,
)

/**
 * @param prefijo nombre del archivo temporal de la cámara («cancha», «comprobante»)
 * @param alElegir recibe la foto tomada o elegida
 */
@Composable
fun rememberSelectorFoto(prefijo: String, alElegir: (Uri) -> Unit): SelectorFoto {
    val contexto = LocalContext.current
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(alElegir)
    }
    var fotoCamara by rememberSaveable { mutableStateOf<Uri?>(null) }
    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { tomada ->
        if (tomada) fotoCamara?.let(alElegir)
    }
    return remember(galeria, camara) {
        SelectorFoto(
            tomarFoto = {
                val destino = archivoParaFoto(contexto, prefijo)
                fotoCamara = destino
                camara.launch(destino)
            },
            elegirDeGaleria = {
                galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        )
    }
}

/** Archivo temporal para la cámara, en la carpeta que comparte el FileProvider (`res/xml/rutas_archivos.xml`). */
private fun archivoParaFoto(contexto: Context, prefijo: String): Uri {
    val carpeta = File(contexto.cacheDir, "fotos").apply { mkdirs() }
    val archivo = File(carpeta, "${prefijo}_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(contexto, "${contexto.packageName}.archivos", archivo)
}
