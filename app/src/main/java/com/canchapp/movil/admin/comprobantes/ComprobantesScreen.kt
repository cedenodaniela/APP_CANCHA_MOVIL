package com.canchapp.movil.admin.comprobantes

import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.canchapp.movil.R
import com.canchapp.movil.admin.comprobantes.data.ComprobantePendienteDto
import com.canchapp.movil.ui.componentes.AlVolverAPantalla
import com.canchapp.movil.ui.componentes.Aviso
import com.canchapp.movil.ui.componentes.DeslizarParaActualizar
import com.canchapp.movil.ui.componentes.BotonMenu
import com.canchapp.movil.ui.componentes.TipoAviso
import com.canchapp.movil.ui.componentes.textoDe
import com.canchapp.movil.ui.theme.Violeta
import com.canchapp.movil.ui.theme.CanchAppTheme
import com.canchapp.movil.ui.theme.Naranja
import com.canchapp.movil.ui.theme.Rojo
import com.canchapp.movil.ui.theme.TextoSuave
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.canchapp.movil.ui.theme.NegroAzulado

/** Etiquetas para las pruebas de pantalla. */
object EtiquetasComprobantes {
    const val APROBAR = "comprobantes_aprobar"
    const val RECHAZAR = "comprobantes_rechazar"
    const val CONFIRMAR = "comprobantes_confirmar"
    const val MOTIVO = "comprobantes_motivo"
    const val REINTENTAR = "comprobantes_reintentar"
    fun tarjeta(reservaId: Long) = "comprobantes_tarjeta_$reservaId"
}

/** Las dos pestañas de Comprobantes: lo que falta revisar y el historial (RF-09). */
enum class PestanaComprobantes { POR_REVISAR, HISTORIAL }

/** Lo que el administrador puede hacer en la pantalla de comprobantes. */
data class AccionesComprobantes(
    val alAbrirMenu: () -> Unit = {},
    val alRecargar: () -> Unit = {},
    /** Deslizar hacia abajo para actualizar. */
    val alRefrescar: () -> Unit = {},
    val alAbrir: (ComprobantePendienteDto) -> Unit = {},
    val alCerrar: () -> Unit = {},
    val alAprobar: () -> Unit = {},
    val alRechazar: (motivo: String) -> Unit = {},
    val urlImagen: (reservaId: Long) -> String = { "" },
)

private val LOCALE_EC: Locale = Locale.forLanguageTag("es-EC")
private val ZONA: ZoneId = ZoneId.of("America/Guayaquil")
private val FORMATO_FECHA = DateTimeFormatter.ofPattern("EEE d/MM", LOCALE_EC)
private val FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm")

/** Motivos frecuentes del rechazo: solo llenan el texto, que el administrador puede editar. */
private val MOTIVOS_RAPIDOS = listOf(
    R.string.motivo_monto_no_coincide,
    R.string.motivo_comprobante_ilegible,
    R.string.motivo_transferencia_no_llego,
)

/**
 * Pantalla 8 · Comprobantes del administrador (RF-09).
 *
 * «Por revisar» lista los comprobantes en verificación, del que espera más al más reciente. Al abrir uno
 * se ve la foto grande con el monto esperado, y se aprueba o se rechaza con motivo (RN-06), siempre con
 * confirmación. «Historial» muestra los aprobados y rechazados, con quién y cuándo los revisó.
 */
@Composable
fun ComprobantesScreen(alAbrirMenu: () -> Unit, viewModel: ComprobantesViewModel = hiltViewModel()) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    var pestana by rememberSaveable { mutableStateOf(PestanaComprobantes.POR_REVISAR) }
    AlVolverAPantalla(viewModel::alVolver)
    ComprobantesContenido(
        pestana = pestana,
        alElegirPestana = { pestana = it },
        historial = { HistorialComprobantesScreen() },
        estado = estado,
        acciones = AccionesComprobantes(
            alAbrirMenu = alAbrirMenu,
            alRecargar = viewModel::cargar,
            alRefrescar = viewModel::refrescar,
            alAbrir = viewModel::abrir,
            alCerrar = viewModel::cerrar,
            alAprobar = viewModel::aprobar,
            alRechazar = viewModel::rechazar,
            urlImagen = viewModel::urlImagen,
        ),
    )
}

/** Comprobantes sin estado propio: se prueba y se previsualiza con cualquier [EstadoComprobantes]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComprobantesContenido(
    estado: EstadoComprobantes,
    acciones: AccionesComprobantes,
    pestana: PestanaComprobantes = PestanaComprobantes.POR_REVISAR,
    alElegirPestana: (PestanaComprobantes) -> Unit = {},
    historial: @Composable () -> Unit = {},
) {
    val abierto = estado.seleccionado
    BackHandler(enabled = abierto != null, onBack = acciones.alCerrar)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (abierto == null) R.string.titulo_comprobantes else R.string.titulo_revisar_comprobante)) },
                navigationIcon = {
                    if (abierto == null) {
                        BotonMenu(acciones.alAbrirMenu)
                    } else {
                        IconButton(onClick = acciones.alCerrar) {
                            Icon(painterResource(R.drawable.ic_atras), contentDescription = stringResource(R.string.accion_volver))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NegroAzulado,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { relleno ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(relleno),
        ) {
        if (abierto == null) {
            PrimaryTabRow(selectedTabIndex = pestana.ordinal) {
                Tab(
                    selected = pestana == PestanaComprobantes.POR_REVISAR,
                    onClick = { alElegirPestana(PestanaComprobantes.POR_REVISAR) },
                    text = {
                        Text(
                            if (estado.pendientes.isEmpty()) stringResource(R.string.pestana_por_revisar)
                            else "${stringResource(R.string.pestana_por_revisar)} (${estado.pendientes.size})",
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                Tab(
                    selected = pestana == PestanaComprobantes.HISTORIAL,
                    onClick = { alElegirPestana(PestanaComprobantes.HISTORIAL) },
                    text = { Text(stringResource(R.string.pestana_historial_comprobantes)) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
        if (abierto == null && pestana == PestanaComprobantes.HISTORIAL) {
            historial()
        } else DeslizarParaActualizar(
            refrescando = estado.refrescando,
            alRefrescar = acciones.alRefrescar,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (abierto == null) Lista(estado, acciones) else Detalle(abierto, estado, acciones)
            }
        }
        }
    }
}

@Composable
private fun Lista(estado: EstadoComprobantes, acciones: AccionesComprobantes) {
    when (estado.ultimaRevision) {
        Revision.APROBADO -> Aviso(stringResource(R.string.texto_pago_aprobado_admin), tipo = TipoAviso.EXITO)
        Revision.RECHAZADO -> Aviso(stringResource(R.string.texto_comprobante_rechazado_admin), tipo = TipoAviso.EXITO)
        null -> Unit
    }
    estado.errorRevision?.let { Aviso(textoDe(it)) }
    when {
        estado.cargando -> Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { CircularProgressIndicator() }
        estado.error != null && estado.pendientes.isEmpty() -> {
            Aviso(textoDe(estado.error))
            OutlinedButton(
                onClick = acciones.alRecargar,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(EtiquetasComprobantes.REINTENTAR),
            ) { Text(stringResource(R.string.accion_reintentar)) }
        }
        estado.pendientes.isEmpty() -> Text(stringResource(R.string.sin_comprobantes), style = MaterialTheme.typography.bodyLarge)
        else -> {
            Text(
                pluralStringResource(R.plurals.ayuda_comprobantes, estado.pendientes.size, estado.pendientes.size),
                style = MaterialTheme.typography.bodyMedium,
                color = TextoSuave,
            )
            estado.pendientes.forEach { c -> Tarjeta(c) { acciones.alAbrir(c) } }
        }
    }
}

@Composable
private fun Tarjeta(c: ComprobantePendienteDto, alAbrir: () -> Unit) {
    OutlinedCard(
        onClick = alAbrir,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(EtiquetasComprobantes.tarjeta(c.reservaId)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(c.cliente, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("$${c.montoEsperado ?: c.total}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary)
            }
            Text("${c.cancha} · ${fecha(c.fecha)} · ${c.inicio} – ${c.fin}", style = MaterialTheme.typography.bodyMedium)
            if (c.cancelacionSolicitada) AlertaCancelacion()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.estado_en_verificacion), style = MaterialTheme.typography.labelLarge,
                    color = Violeta, fontWeight = FontWeight.SemiBold)
                hora(c.subidoEn)?.let {
                    Text(stringResource(R.string.texto_subido_a_las, it), style = MaterialTheme.typography.labelLarge, color = TextoSuave)
                }
            }
        }
    }
}

@Composable
private fun Detalle(c: ComprobantePendienteDto, estado: EstadoComprobantes, acciones: AccionesComprobantes) {
    var confirmandoAprobar by rememberSaveable(c.reservaId) { mutableStateOf(false) }
    var rechazando by rememberSaveable(c.reservaId) { mutableStateOf(false) }

    AsyncImage(
        model = acciones.urlImagen(c.reservaId),
        contentDescription = stringResource(R.string.descripcion_comprobante_de, c.cliente),
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
    if (c.cancelacionSolicitada) AlertaCancelacion()
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Fila(R.string.etiqueta_cliente, c.cliente)
            c.telefono?.let { Fila(R.string.campo_telefono_cliente, it) }
            Fila(R.string.etiqueta_cancha, c.cancha)
            Fila(R.string.etiqueta_horario, "${fecha(c.fecha)} · ${c.inicio} – ${c.fin}")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.etiqueta_monto_esperado), style = MaterialTheme.typography.titleMedium)
                Text("$${c.montoEsperado ?: c.total}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    estado.errorRevision?.let { Aviso(textoDe(it)) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { rechazando = true },
            enabled = !estado.revisando,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Rojo),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 52.dp)
                .testTag(EtiquetasComprobantes.RECHAZAR),
        ) { Text(stringResource(R.string.accion_rechazar)) }
        Button(
            onClick = { confirmandoAprobar = true },
            enabled = !estado.revisando,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 52.dp)
                .testTag(EtiquetasComprobantes.APROBAR),
        ) {
            if (estado.revisando) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text(stringResource(R.string.accion_aprobar))
            }
        }
    }

    if (confirmandoAprobar) {
        AlertDialog(
            onDismissRequest = { confirmandoAprobar = false },
            title = { Text(stringResource(R.string.titulo_aprobar_pago)) },
            text = { Text(stringResource(R.string.texto_aprobar_pago, c.montoEsperado ?: c.total, c.cliente)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmandoAprobar = false
                        acciones.alAprobar()
                    },
                    modifier = Modifier.testTag(EtiquetasComprobantes.CONFIRMAR),
                ) { Text(stringResource(R.string.accion_aprobar)) }
            },
            dismissButton = { TextButton(onClick = { confirmandoAprobar = false }) { Text(stringResource(R.string.accion_cancelar)) } },
        )
    }
    if (rechazando) {
        DialogoRechazo(
            alConfirmar = { motivo ->
                rechazando = false
                acciones.alRechazar(motivo)
            },
            alCancelar = { rechazando = false },
        )
    }
}

/**
 * Pide el motivo del rechazo (RN-06). Los botones rápidos solo llenan el texto; que no quede vacío
 * es ayuda de escritura: el backend vuelve a validarlo.
 */
@Composable
private fun DialogoRechazo(alConfirmar: (String) -> Unit, alCancelar: () -> Unit) {
    var motivo by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = alCancelar,
        title = { Text(stringResource(R.string.titulo_rechazar_comprobante)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.texto_rechazar_comprobante), style = MaterialTheme.typography.bodyMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MOTIVOS_RAPIDOS.forEach { id ->
                        val texto = stringResource(id)
                        SuggestionChip(onClick = { motivo = texto }, label = { Text(texto) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                OutlinedTextField(
                    value = motivo,
                    onValueChange = { if (it.length <= MOTIVO_MAXIMO) motivo = it },
                    label = { Text(stringResource(R.string.campo_motivo)) },
                    supportingText = { Text("${motivo.length} / $MOTIVO_MAXIMO") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(EtiquetasComprobantes.MOTIVO),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { alConfirmar(motivo) },
                enabled = motivo.isNotBlank(),
                modifier = Modifier.testTag(EtiquetasComprobantes.CONFIRMAR),
            ) { Text(stringResource(R.string.accion_rechazar), color = if (motivo.isNotBlank()) Rojo else TextoSuave) }
        },
        dismissButton = { TextButton(onClick = alCancelar) { Text(stringResource(R.string.accion_cancelar)) } },
    )
}

/** RN-11: el cliente quiso cancelar con el comprobante en verificación. Con ícono y texto, no solo color. */
@Composable
private fun AlertaCancelacion() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_alerta), contentDescription = null, tint = Naranja, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(6.dp))
        Text(stringResource(R.string.alerta_cliente_quiere_cancelar), style = MaterialTheme.typography.labelLarge,
            color = Naranja, fontWeight = FontWeight.SemiBold)
    }
}

/** Largo del campo de texto, igual que la columna del backend. */
private const val MOTIVO_MAXIMO = 300

@Composable
private fun Fila(etiqueta: Int, valor: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(etiqueta), style = MaterialTheme.typography.bodyMedium, color = TextoSuave)
        Spacer(Modifier.size(12.dp))
        Text(valor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}

/** «dom 29/11». Si la fecha no se puede leer, se muestra como llegó. */
private fun fecha(fecha: String): String =
    runCatching { LocalDate.parse(fecha).format(FORMATO_FECHA) }.getOrDefault(fecha)

/** Hora de subida en Calceta («15:10»), nunca en la zona del celular. */
private fun hora(instante: String?): String? =
    instante?.let { runCatching { Instant.parse(it).atZone(ZONA).format(FORMATO_HORA) }.getOrNull() }

private val PREVIA = ComprobantePendienteDto(9, "Ana Mera", "0991234567", 1, "Cancha 1", "2026-11-29", "18:00", "19:00",
    "25.00", "2026-11-28T15:10:00Z")

@Preview(showSystemUi = true)
@Composable
private fun ComprobantesListaPreview() {
    CanchAppTheme {
        ComprobantesContenido(
            EstadoComprobantes(cargando = false, pendientes = listOf(PREVIA, PREVIA.copy(reservaId = 10, cliente = "Luis Zambrano"))),
            AccionesComprobantes(),
        )
    }
}

@Preview(showSystemUi = true)
@Composable
private fun ComprobanteDetallePreview() {
    CanchAppTheme {
        ComprobantesContenido(EstadoComprobantes(cargando = false, pendientes = listOf(PREVIA), seleccionado = PREVIA), AccionesComprobantes())
    }
}
