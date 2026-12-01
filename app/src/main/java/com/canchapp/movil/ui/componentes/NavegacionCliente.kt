package com.canchapp.movil.ui.componentes

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.canchapp.movil.R
import com.canchapp.movil.ui.theme.CanchAppTheme

/** Secciones principales del cliente, en el orden de la barra inferior. */
enum class SeccionCliente(@StringRes val titulo: Int, @DrawableRes val icono: Int) {
    RESERVAR(R.string.titulo_reservar, R.drawable.ic_cancha),
    MIS_RESERVAS(R.string.titulo_mis_reservas, R.drawable.ic_agenda),
    AVISOS(R.string.titulo_avisos, R.drawable.ic_campana),
}

/** Etiquetas para las pruebas de pantalla. */
object EtiquetasNavegacionCliente {
    fun seccion(s: SeccionCliente) = "cliente_${s.name}"
}

/**
 * Barra inferior del cliente: «Reservar», «Mis reservas» (RF-14) y «Avisos» (RF-16), siempre a un toque.
 * «Avisos» lleva una insignia con los que faltan por leer.
 *
 * Envuelve una pantalla principal, que conserva su propia barra superior. La barra se queda con el
 * espacio de la navegación del sistema, así la pantalla de adentro no lo vuelve a reservar.
 */
@Composable
fun NavegacionCliente(
    actual: SeccionCliente,
    alIrA: (SeccionCliente) -> Unit,
    noLeidos: Long = 0,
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
                        icon = {
                            if (seccion == SeccionCliente.AVISOS && noLeidos > 0) {
                                InsigniaAvisos(noLeidos) { Icon(painterResource(seccion.icono), contentDescription = null) }
                            } else {
                                Icon(painterResource(seccion.icono), contentDescription = null)
                            }
                        },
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

/** El número de avisos sin leer sobre un ícono; los lectores de pantalla lo dicen con palabras. */
@Composable
fun InsigniaAvisos(noLeidos: Long, icono: @Composable () -> Unit) {
    val descripcion = pluralStringResource(R.plurals.avisos_no_leidos, noLeidos.toInt(), noLeidos.toInt())
    BadgedBox(
        badge = { Badge { Text(if (noLeidos > 99) "99+" else noLeidos.toString()) } },
        modifier = Modifier.semantics { contentDescription = descripcion },
    ) { icono() }
}

@Preview(showSystemUi = true)
@Composable
private fun NavegacionClientePreview() {
    CanchAppTheme { NavegacionCliente(SeccionCliente.MIS_RESERVAS, {}) { PantallaPendiente("Mis reservas", "RF-14") } }
}
