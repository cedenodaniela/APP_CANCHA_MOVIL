package com.canchapp.movil.ui.componentes

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/**
 * Llama a [alVolver] cada vez que la pantalla vuelve a verse: al regresar de otra sección, con «atrás»
 * o al volver a la app desde el fondo. Así los datos no se quedan viejos sin tocar «Actualizar».
 *
 * También se llama al abrir la pantalla por primera vez; el ViewModel ignora la llamada si está cargando
 * o si acaba de cargar.
 */
@Composable
fun AlVolverAPantalla(alVolver: () -> Unit) {
    val accion by rememberUpdatedState(alVolver)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { accion() }
}

/**
 * Deslizar hacia abajo para actualizar. El contenido debe poder desplazarse (una lista o una columna
 * con scroll) para que el gesto llegue.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeslizarParaActualizar(
    refrescando: Boolean,
    alRefrescar: () -> Unit,
    modifier: Modifier = Modifier,
    contenido: @Composable BoxScope.() -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = refrescando,
        onRefresh = alRefrescar,
        modifier = modifier,
        contentAlignment = Alignment.TopCenter,
        content = contenido,
    )
}
