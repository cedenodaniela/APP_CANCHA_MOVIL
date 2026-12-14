package com.canchapp.movil.perfil

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.canchapp.movil.R
import com.canchapp.movil.auth.componentes.CampoContrasena
import com.canchapp.movil.core.red.MensajeError
import com.canchapp.movil.perfil.data.ClientePerfilDto
import com.canchapp.movil.perfil.data.PagoEfectivoDto
import com.canchapp.movil.perfil.data.PerfilDto
import com.canchapp.movil.ui.componentes.Aviso
import com.canchapp.movil.ui.componentes.TipoAviso
import com.canchapp.movil.ui.componentes.textoDe
import com.canchapp.movil.ui.theme.CanchAppTheme
import com.canchapp.movil.ui.theme.FondoError
import com.canchapp.movil.ui.theme.FondoExito
import com.canchapp.movil.ui.theme.NegroAzulado
import com.canchapp.movil.ui.theme.Rojo
import com.canchapp.movil.ui.theme.Verde
import com.canchapp.movil.ui.theme.VerdeTierno
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Etiquetas para las pruebas de pantalla. */
object EtiquetasPerfil {
    const val EDITAR = "perfil_editar"
    const val NOMBRE = "perfil_nombre"
    const val APELLIDO = "perfil_apellido"
    const val TELEFONO = "perfil_telefono"
    const val GUARDAR = "perfil_guardar"
    const val SALDO = "perfil_saldo"
    const val EFECTIVO = "perfil_efectivo"
    const val CAMBIAR_CONTRASENA = "perfil_cambiar_contrasena"
    const val CONTRASENA_ACTUAL = "perfil_contrasena_actual"
    const val CONTRASENA_NUEVA = "perfil_contrasena_nueva"
    const val CONTRASENA_CONFIRMACION = "perfil_contrasena_confirmacion"
    const val ENVIAR_CONTRASENA = "perfil_enviar_contrasena"
    const val REINTENTAR = "perfil_reintentar"
}

private val LOCALE_EC: Locale = Locale.forLanguageTag("es-EC")
private val FORMATO_MES = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", LOCALE_EC)

/**
 * Pantalla 18 · Mi perfil (RF-24), conectada a sus ViewModels.
 *
 * @param navegacion el ícono de la barra superior: ☰ para el administrador, «atrás» para el cliente
 */
@Composable
fun PerfilScreen(
    navegacion: @Composable () -> Unit,
    viewModel: PerfilViewModel = hiltViewModel(),
    contrasena: CambiarContrasenaViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val cambio by contrasena.estado.collectAsStateWithLifecycle()
    PerfilContenido(
        estado = estado,
        cambio = cambio,
        navegacion = navegacion,
        acciones = AccionesPerfil(
            alReintentar = viewModel::cargar,
            alEditar = viewModel::empezarEdicion,
            alCambiar = viewModel::editar,
            alGuardar = viewModel::guardar,
            alCancelar = viewModel::cancelarEdicion,
            alCambiarActual = contrasena::cambiarActual,
            alCambiarNueva = contrasena::cambiarNueva,
            alCambiarConfirmacion = contrasena::cambiarConfirmacion,
            alEnviarContrasena = contrasena::enviar,
            alCerrarContrasena = contrasena::reiniciar,
        ),
    )
}

/** Lo que la persona puede hacer en su perfil. */
data class AccionesPerfil(
    val alReintentar: () -> Unit = {},
    val alEditar: () -> Unit = {},
    val alCambiar: (FormularioPerfil.() -> FormularioPerfil) -> Unit = {},
    val alGuardar: () -> Unit = {},
    val alCancelar: () -> Unit = {},
    val alCambiarActual: (String) -> Unit = {},
    val alCambiarNueva: (String) -> Unit = {},
    val alCambiarConfirmacion: (String) -> Unit = {},
    val alEnviarContrasena: () -> Unit = {},
    val alCerrarContrasena: () -> Unit = {},
)

/** «Mi perfil» sin estado propio: se prueba y se previsualiza con cualquier estado. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerfilContenido(
    estado: EstadoPerfil,
    cambio: EstadoCambioContrasena,
    navegacion: @Composable () -> Unit = {},
    acciones: AccionesPerfil = AccionesPerfil(),
) {
    var hojaAbierta by rememberSaveable { mutableStateOf(false) }
    // La hoja se cierra sola cuando el cambio sale bien; el aviso queda en la pantalla.
    LaunchedEffect(cambio.cambiada) { if (cambio.cambiada) hojaAbierta = false }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.titulo_perfil)) },
                navigationIcon = navegacion,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NegroAzulado,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { relleno ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno),
            contentAlignment = Alignment.TopCenter,
        ) {
            val perfil = estado.perfil
            when {
                estado.cargando -> Cargando()
                estado.errorCarga != null -> ErrorDeCarga(estado.errorCarga, acciones.alReintentar)
                perfil != null -> Perfil(perfil, estado, cambio.cambiada, acciones) {
                    // Cada vez empieza vacía: lo escrito antes y el aviso del último cambio se olvidan.
                    acciones.alCerrarContrasena()
                    hojaAbierta = true
                }
            }
        }
    }

    if (hojaAbierta) {
        ModalBottomSheet(
            onDismissRequest = {
                hojaAbierta = false
                acciones.alCerrarContrasena()
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            HojaContrasena(cambio, acciones)
        }
    }
}

@Composable
private fun Cargando() {
    Column(
        modifier = Modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.cargando_perfil), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ErrorDeCarga(error: MensajeError, alReintentar: () -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(max = 560.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Aviso(textoDe(error))
        OutlinedButton(
            onClick = alReintentar,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(EtiquetasPerfil.REINTENTAR),
        ) {
            Text(stringResource(R.string.accion_reintentar))
        }
    }
}

@Composable
private fun Perfil(
    perfil: PerfilDto,
    estado: EstadoPerfil,
    contrasenaCambiada: Boolean,
    acciones: AccionesPerfil,
    alAbrirContrasena: () -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Cabecera(perfil)

        if (estado.guardado) Aviso(stringResource(R.string.datos_guardados), tipo = TipoAviso.EXITO)
        if (contrasenaCambiada) Aviso(stringResource(R.string.contrasena_actualizada), tipo = TipoAviso.EXITO)

        Seccion(stringResource(R.string.seccion_datos_cuenta)) {
            if (estado.editando) Formulario(estado, acciones) else Datos(perfil, acciones.alEditar)
        }

        // Solo el cliente: el backend no envía este bloque para un administrador.
        perfil.cliente?.let { cliente ->
            Seccion(stringResource(R.string.seccion_pagos)) { Pagos(cliente) }
        }

        Seccion(stringResource(R.string.seccion_seguridad)) {
            OutlinedButton(
                onClick = alAbrirContrasena,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(EtiquetasPerfil.CAMBIAR_CONTRASENA),
            ) {
                Icon(painterResource(R.drawable.ic_candado), contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.accion_cambiar_contrasena))
            }
        }
    }
}

/** Iniciales, nombre completo y desde cuándo tiene la cuenta. */
@Composable
private fun Cabecera(perfil: PerfilDto) {
    val esCliente = perfil.cliente != null || perfil.rol == "CLIENTE"
    val desde = runCatching { LocalDate.parse(perfil.cuentaCreadaEl).format(FORMATO_MES) }.getOrNull()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(VerdeTierno, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                iniciales(perfil.nombre, perfil.apellido),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Verde,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                "${perfil.nombre} ${perfil.apellido}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(if (esCliente) R.string.rol_cliente else R.string.rol_administrador),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            desde?.let {
                Text(
                    stringResource(if (esCliente) R.string.cliente_desde else R.string.administrador_desde, it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun iniciales(nombre: String, apellido: String): String =
    listOf(nombre, apellido).mapNotNull { it.trim().firstOrNull()?.uppercaseChar() }.joinToString("")

@Composable
private fun Datos(perfil: PerfilDto, alEditar: () -> Unit) {
    Dato(stringResource(R.string.etiqueta_correo), perfil.email)
    Text(
        stringResource(R.string.ayuda_correo_fijo),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    HorizontalDivider()
    Dato(stringResource(R.string.etiqueta_telefono), perfil.telefono?.takeIf { it.isNotBlank() } ?: stringResource(R.string.sin_telefono))
    OutlinedButton(
        onClick = alEditar,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(EtiquetasPerfil.EDITAR),
    ) {
        Text(stringResource(R.string.accion_editar_datos))
    }
}

@Composable
private fun Dato(etiqueta: String, valor: String) {
    Column {
        Text(etiqueta, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valor, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Formulario(estado: EstadoPerfil, acciones: AccionesPerfil) {
    val f = estado.formulario
    val habilitado = !estado.guardando
    Campo(f.nombre, { v -> acciones.alCambiar { copy(nombre = v) } }, R.string.campo_nombre, habilitado, EtiquetasPerfil.NOMBRE)
    Campo(f.apellido, { v -> acciones.alCambiar { copy(apellido = v) } }, R.string.campo_apellido, habilitado, EtiquetasPerfil.APELLIDO)
    Campo(f.telefono, { v -> acciones.alCambiar { copy(telefono = v) } }, R.string.campo_telefono, habilitado,
        EtiquetasPerfil.TELEFONO, KeyboardType.Phone)

    // El aviso queda junto a los botones, donde la persona está mirando al guardar.
    estado.error?.let { Aviso(textoDe(it)) }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(
            onClick = acciones.alCancelar,
            enabled = habilitado,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.accion_cancelar))
        }
        Button(
            onClick = acciones.alGuardar,
            enabled = habilitado,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag(EtiquetasPerfil.GUARDAR),
        ) {
            if (estado.guardando) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.guardando))
            } else {
                Text(stringResource(R.string.accion_guardar_cambios))
            }
        }
    }
}

@Composable
private fun Campo(
    valor: String,
    alCambiar: (String) -> Unit,
    etiqueta: Int,
    habilitado: Boolean,
    etiquetaPrueba: String,
    tipoTeclado: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = alCambiar,
        label = { Text(stringResource(etiqueta)) },
        enabled = habilitado,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = tipoTeclado,
            capitalization = if (tipoTeclado == KeyboardType.Text) KeyboardCapitalization.Words else KeyboardCapitalization.None,
            imeAction = ImeAction.Next,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(etiquetaPrueba),
    )
}

/** Saldo a favor y pago en efectivo del cliente, tal como los calcula el backend (RF-10, RF-11). */
@Composable
private fun Pagos(cliente: ClientePerfilDto) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(EtiquetasPerfil.SALDO),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.etiqueta_saldo_favor), style = MaterialTheme.typography.labelLarge)
            Text(
                stringResource(R.string.ayuda_saldo_favor),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            stringResource(R.string.monto_dolares, cliente.saldoFavor),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = Verde,
        )
    }
    HorizontalDivider()

    val efectivo = cliente.pagoEfectivo
    // Estado con texto y color, nunca solo color (AGENTS.md §6).
    val color = if (efectivo.permitido) Verde else Rojo
    Column(
        modifier = Modifier.testTag(EtiquetasPerfil.EFECTIVO),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.etiqueta_pago_efectivo), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Insignia(
                stringResource(if (efectivo.permitido) R.string.estado_efectivo_disponible else R.string.estado_efectivo_no_disponible),
                color,
                if (efectivo.permitido) FondoExito else FondoError,
            )
        }
        Text(
            if (efectivo.permitido) stringResource(R.string.efectivo_disponible) else efectivo.motivo.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            if (cliente.inasistencias == 0) {
                stringResource(R.string.sin_inasistencias)
            } else {
                pluralStringResource(R.plurals.texto_inasistencias, cliente.inasistencias, cliente.inasistencias)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Insignia(texto: String, color: Color, fondo: Color) {
    Text(
        texto,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = color,
        modifier = Modifier
            .background(fondo, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Hoja inferior para cambiar la contraseña: la actual, la nueva y su confirmación. */
@Composable
private fun HojaContrasena(cambio: EstadoCambioContrasena, acciones: AccionesPerfil) {
    var visibles by rememberSaveable { mutableStateOf(false) }
    val habilitado = !cambio.enviando
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.accion_cambiar_contrasena),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        CampoContrasena(
            valor = cambio.actual,
            alCambiar = acciones.alCambiarActual,
            etiqueta = stringResource(R.string.campo_contrasena_actual),
            visible = visibles,
            alAlternarVisible = { visibles = !visibles },
            tipoContenido = ContentType.Password,
            etiquetaPrueba = EtiquetasPerfil.CONTRASENA_ACTUAL,
            habilitado = habilitado,
            accionTeclado = ImeAction.Next,
        )
        CampoContrasena(
            valor = cambio.nueva,
            alCambiar = acciones.alCambiarNueva,
            etiqueta = stringResource(R.string.campo_contrasena_nueva),
            visible = visibles,
            alAlternarVisible = { visibles = !visibles },
            tipoContenido = ContentType.NewPassword,
            etiquetaPrueba = EtiquetasPerfil.CONTRASENA_NUEVA,
            habilitado = habilitado,
            accionTeclado = ImeAction.Next,
        )
        CampoContrasena(
            valor = cambio.confirmacion,
            alCambiar = acciones.alCambiarConfirmacion,
            etiqueta = stringResource(R.string.campo_confirmar_nueva),
            visible = visibles,
            alAlternarVisible = { visibles = !visibles },
            tipoContenido = ContentType.NewPassword,
            etiquetaPrueba = EtiquetasPerfil.CONTRASENA_CONFIRMACION,
            error = stringResource(R.string.error_confirmacion).takeIf { cambio.noCoinciden },
            habilitado = habilitado,
        )
        cambio.error?.let { Aviso(textoDe(it)) }
        Button(
            onClick = acciones.alEnviarContrasena,
            enabled = habilitado,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag(EtiquetasPerfil.ENVIAR_CONTRASENA),
        ) {
            if (cambio.enviando) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.guardando))
            } else {
                Text(stringResource(R.string.accion_guardar_contrasena))
            }
        }
    }
}

@Composable
private fun Seccion(titulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                titulo,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            contenido()
        }
    }
}

/** Ícono «atrás» para el perfil del cliente, que se abre encima de su sección. */
@Composable
fun BotonVolverPerfil(alVolver: () -> Unit) {
    IconButton(onClick = alVolver) {
        Icon(painterResource(R.drawable.ic_atras), contentDescription = stringResource(R.string.accion_volver))
    }
}

private val ANA = PerfilDto(
    id = 7, nombre = "Ana", apellido = "Pérez", email = "ana@correo.com", telefono = "0991111111",
    rol = "CLIENTE", cuentaCreadaEl = "2026-11-01",
    cliente = ClientePerfilDto("12.50", 1, PagoEfectivoDto(false, "Por una inasistencia anterior, solo puedes reservar pagando por transferencia.")),
)

@Preview(showSystemUi = true)
@Composable
private fun PerfilClientePreview() {
    CanchAppTheme { PerfilContenido(EstadoPerfil(cargando = false, perfil = ANA), EstadoCambioContrasena()) }
}

@Preview(showSystemUi = true)
@Composable
private fun PerfilEditandoPreview() {
    CanchAppTheme {
        PerfilContenido(
            EstadoPerfil(
                cargando = false,
                perfil = ANA,
                editando = true,
                formulario = FormularioPerfil("Ana", "", "0991111111"),
                error = MensajeError.DelServidor("DATOS_INVALIDOS", "El campo apellido es obligatorio."),
            ),
            EstadoCambioContrasena(),
        )
    }
}

@Preview(showSystemUi = true)
@Composable
private fun PerfilAdministradorPreview() {
    CanchAppTheme {
        PerfilContenido(
            EstadoPerfil(cargando = false, perfil = ANA.copy(nombre = "Luis", apellido = "Mora", rol = "ADMINISTRADOR", cliente = null)),
            EstadoCambioContrasena(),
        )
    }
}
