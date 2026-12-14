package com.canchapp.movil.perfil

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.canchapp.movil.perfil.data.ClientePerfilDto
import com.canchapp.movil.perfil.data.PagoEfectivoDto
import com.canchapp.movil.perfil.data.PerfilDto
import com.canchapp.movil.ui.theme.CanchAppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Pantalla 18 · Mi perfil (RF-24), con un emulador (`./gradlew connectedDebugAndroidTest`). */
@RunWith(AndroidJUnit4::class)
class PerfilContenidoTest {

    @get:Rule
    val reglaCompose = createComposeRule()

    private val motivo = "Por una inasistencia anterior, solo puedes reservar pagando por transferencia."
    private val cliente = PerfilDto(
        id = 7, nombre = "Ana", apellido = "Pérez", email = "ana@correo.com", telefono = "0991111111",
        rol = "CLIENTE", cuentaCreadaEl = "2026-11-01",
        cliente = ClientePerfilDto("12.50", 1, PagoEfectivoDto(false, motivo)),
    )

    private fun mostrar(perfil: PerfilDto, acciones: AccionesPerfil = AccionesPerfil()) {
        reglaCompose.setContent {
            CanchAppTheme { PerfilContenido(EstadoPerfil(cargando = false, perfil = perfil), EstadoCambioContrasena(), acciones = acciones) }
        }
    }

    @Test
    fun dadoUnCliente_entoncesVeSuSaldoYElMotivoDeNoPagarEnEfectivo() {
        mostrar(cliente)

        reglaCompose.onNodeWithText("ana@correo.com").assertIsDisplayed()
        reglaCompose.onNodeWithText("Cliente desde noviembre de 2026").assertIsDisplayed()
        reglaCompose.onNodeWithText("$12.50").performScrollTo().assertIsDisplayed()
        reglaCompose.onNodeWithText("No disponible").performScrollTo().assertIsDisplayed()
        reglaCompose.onNodeWithText(motivo).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun dadoUnAdministrador_entoncesNoVeSaldoNiPagoEnEfectivo() {
        mostrar(cliente.copy(rol = "ADMINISTRADOR", cliente = null))

        reglaCompose.onNodeWithText("Administrador desde noviembre de 2026").assertIsDisplayed()
        reglaCompose.onNodeWithTag(EtiquetasPerfil.SALDO).assertDoesNotExist()
        reglaCompose.onNodeWithTag(EtiquetasPerfil.EFECTIVO).assertDoesNotExist()
    }

    @Test
    fun dadoElPerfil_cuandoPulsaEditar_entoncesPideAbrirElFormulario() {
        var edito = false
        mostrar(cliente, AccionesPerfil(alEditar = { edito = true }))

        reglaCompose.onNodeWithTag(EtiquetasPerfil.EDITAR).performScrollTo().performClick()

        assertTrue(edito)
    }

    @Test
    fun dadoElPerfil_cuandoPulsaCambiarContrasena_entoncesAbreLaHojaConLosTresCampos() {
        mostrar(cliente)

        reglaCompose.onNodeWithTag(EtiquetasPerfil.CAMBIAR_CONTRASENA).performScrollTo().performClick()

        reglaCompose.onNodeWithTag(EtiquetasPerfil.CONTRASENA_ACTUAL).assertIsDisplayed()
        reglaCompose.onNodeWithTag(EtiquetasPerfil.CONTRASENA_NUEVA).assertIsDisplayed()
        reglaCompose.onNodeWithTag(EtiquetasPerfil.CONTRASENA_CONFIRMACION).assertIsDisplayed()
    }
}
