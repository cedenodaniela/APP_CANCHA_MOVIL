package com.canchapp.movil.ui.componentes

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.canchapp.movil.R
import com.canchapp.movil.ui.theme.CanchAppTheme

/** Secciones principales del cliente, en el orden de la barra inferior. */
enum class SeccionCliente(@StringRes val titulo: Int, @DrawableRes val icono: Int) {
    RESERVAR(R.string.titulo_reservar, R.drawable.ic_cancha),
    MIS_RESERVAS(R.string.titulo_mis_reservas, R.drawable.ic_agenda),
}

/** Etiquetas para las pruebas de pantalla. */
object EtiquetasNavegacionCliente {
    fun seccion(s: SeccionCliente) = "cliente_${s.name}"
}

/**
 * Barra inferior del cliente: «Reservar» y «Mis reservas» (RF-14), siempre a un toque.
 *
 * Envuelve una pantalla principal, que conserva su propia barra superior. La barra se queda con el
 * espacio de la navegación del sistema, así la pantalla de adentro no lo vuelve a reservar.
 */
@Composable
fun NavegacionCliente(
    actual: SeccionCliente,
    alIrA: (SeccionCliente) -> Unit,
    contenido: @Composable () -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar {
                SeccionCliente.entries.forEach { seccion ->
                    NavigationBarItem(
                        selected = seccion == actual,
                        onClick = { if (seccion != actual) alIrA(seccion) },
                        icon = { Icon(painterResource(seccion.icono), contentDescription = null) },
                        label = { Text(stringResource(seccion.titulo)) },
                        modifier = Modifier.testTag(EtiquetasNavegacionCliente.seccion(seccion)),
                    )
                }
            }
        },
    ) { relleno ->
        Box(
            Modifier
                .padding(relleno)
                .consumeWindowInsets(relleno),
        ) { contenido() }
    }
}

@Preview(showSystemUi = true)
@Composable
private fun NavegacionClientePreview() {
    CanchAppTheme { NavegacionCliente(SeccionCliente.MIS_RESERVAS, {}) { PantallaPendiente("Mis reservas", "RF-14") } }
}
