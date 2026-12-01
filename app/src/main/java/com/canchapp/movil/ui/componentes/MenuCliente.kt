package com.canchapp.movil.ui.componentes

import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.canchapp.movil.R
import com.canchapp.movil.ui.theme.CanchAppTheme
import kotlinx.coroutines.launch

/**
 * Menú lateral (hamburguesa) del cliente, con la misma cabecera que el del administrador: quién inició
 * sesión y «Salir», que pide confirmación.
 *
 * Las secciones del cliente (Reservar, Mis reservas, Avisos) siguen en la barra inferior: el menú no las
 * repite. Envuelve a [NavegacionCliente], así el menú se abre por encima de la barra.
 *
 * @param nombre el nombre del cliente, para la cabecera
 */
@Composable
fun MenuCliente(
    nombre: String,
    alSalir: () -> Unit,
    contenido: @Composable (abrirMenu: () -> Unit) -> Unit,
) {
    val cajon = rememberDrawerState(DrawerValue.Closed)
    val alcance = rememberCoroutineScope()
    var confirmandoSalida by rememberSaveable { mutableStateOf(false) }

    ModalNavigationDrawer(
        drawerState = cajon,
        drawerContent = {
            ContenidoMenuCliente(
                nombre = nombre,
                alSalir = {
                    alcance.launch { cajon.close() }
                    confirmandoSalida = true
                },
            )
        },
    ) {
        contenido { alcance.launch { cajon.open() } }
    }

    if (confirmandoSalida) {
        DialogoCerrarSesion(
            alConfirmar = {
                confirmandoSalida = false
                alSalir()
            },
            alCancelar = { confirmandoSalida = false },
        )
    }
}

/** Lo que se ve dentro del menú del cliente. Separado para probarlo y previsualizarlo sin el cajón. */
@Composable
fun ContenidoMenuCliente(nombre: String, alSalir: () -> Unit) {
    ModalDrawerSheet(modifier = Modifier.widthIn(max = 320.dp)) {
        CabeceraMenu(nombre, R.string.rol_cliente)
        OpcionSalir(alSalir)
    }
}

@Preview(showSystemUi = true)
@Composable
private fun ContenidoMenuClientePreview() {
    CanchAppTheme { ContenidoMenuCliente("Ana", {}) }
}
