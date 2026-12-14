package com.canchapp.movil.avisos

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.canchapp.movil.R
import com.canchapp.movil.avisos.data.AvisoDto
import com.canchapp.movil.ui.componentes.AlVolverAPantalla
import com.canchapp.movil.ui.componentes.Aviso
import com.canchapp.movil.ui.componentes.DeslizarParaActualizar
import com.canchapp.movil.ui.theme.Violeta
import com.canchapp.movil.ui.theme.CanchAppTheme
import com.canchapp.movil.ui.theme.Naranja
import com.canchapp.movil.ui.theme.Rojo
import com.canchapp.movil.ui.theme.TextoSuave
import com.canchapp.movil.ui.theme.Verde
import com.canchapp.movil.ui.componentes.textoDe
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.canchapp.movil.ui.theme.NegroAzulado

/** Etiquetas para las pruebas de pantalla. */
object EtiquetasAvisos {
    const val MARCAR_TODOS = "avisos_marcar_todos"
    const val REINTENTAR = "avisos_reintentar"
    const val CARGAR_MAS = "avisos_cargar_mas"
    fun aviso(id: Long) = "aviso_$id"
    fun enlace(id: Long) = "aviso_enlace_$id"
}

/** El botón de un aviso que lleva a otra pantalla: «Ver reserva», «Ver comprobantes»… */
data class EnlaceAviso(@StringRes val texto: Int, val ir: () -> Unit)

private val LOCALE_EC: Locale = Locale.forLanguageTag("es-EC")
private val ZONA: ZoneId = ZoneId.of("America/Guayaquil")
private val FORMATO = DateTimeFormatter.ofPattern("EEE d MMM · HH:mm", LOCALE_EC).withZone(ZONA)

/**
 * Pantalla 6 · Avisos (RF-16), para el cliente y el administrador.
 *
 * Tocar un aviso solo lo marca como leído: la persona se queda en la lista. Si el aviso habla de algo que
 * se puede abrir, lleva un botón aparte («Ver reserva», «Ver comprobantes»…) que también lo marca.
 *
 * @param navegacion el ícono de la barra superior: ☰ para el administrador; nada para el cliente, que
 *                   usa la barra inferior
 * @param enlaceDe el botón de cada aviso, o `null` si no lleva a ninguna pantalla
 */
@Composable
fun AvisosScreen(
    navegacion: @Composable () -> Unit = {},
    enlaceDe: (AvisoDto) -> EnlaceAviso? = { null },
    viewModel: AvisosViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    AlVolverAPantalla(viewModel::alVolver)
    AvisosContenido(
        estado = estado,
        navegacion = navegacion,
        alAbrir = viewModel::marcarLeido,
        enlaceDe = { aviso ->
            enlaceDe(aviso)?.let { enlace ->
                enlace.copy(ir = {
                    viewModel.marcarLeido(aviso)
                    enlace.ir()
                })
            }
        },
        alMarcarTodos = viewModel::marcarTodosLeidos,
        alRecargar = viewModel::recargar,
        alRefrescar = viewModel::refrescar,
        alCargarMas = viewModel::cargarMas,
    )
}

/** Avisos sin estado propio: se prueba y se previsualiza con cualquier [EstadoAvisos]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvisosContenido(
    estado: EstadoAvisos,
    navegacion: @Composable () -> Unit = {},
    alAbrir: (AvisoDto) -> Unit = {},
    enlaceDe: (AvisoDto) -> EnlaceAviso? = { null },
    alMarcarTodos: () -> Unit = {},
    alRecargar: () -> Unit = {},
    alRefrescar: () -> Unit = {},
    alCargarMas: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.titulo_avisos)) },
                navigationIcon = navegacion,
                actions = {
                    if (estado.noLeidos > 0) {
                        TextButton(onClick = alMarcarTodos, modifier = Modifier.testTag(EtiquetasAvisos.MARCAR_TODOS)) {
                            Text(stringResource(R.string.accion_marcar_todos_leidos), color = MaterialTheme.colorScheme.onPrimary)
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
        DeslizarParaActualizar(
            refrescando = estado.refrescando,
            alRefrescar = alRefrescar,
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno),
        ) {
            when {
                estado.cargando && estado.avisos.isEmpty() -> CircularProgressIndicator(Modifier.padding(32.dp))
                estado.error != null -> Column(
                    Modifier
                        .widthIn(max = 560.dp)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Aviso(textoDe(estado.error))
                    OutlinedButton(
                        onClick = alRecargar,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag(EtiquetasAvisos.REINTENTAR),
                    ) { Text(stringResource(R.string.accion_reintentar)) }
                }
                estado.avisos.isEmpty() -> Column(
                    Modifier
                        .widthIn(max = 560.dp)
                        // Con scroll, para que el gesto de deslizar funcione también sin avisos.
                        .verticalScroll(rememberScrollState())
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_campana), contentDescription = null, tint = TextoSuave,
                        modifier = Modifier.size(48.dp))
                    Text(stringResource(R.string.avisos_vacio), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.avisos_vacio_ayuda), style = MaterialTheme.typography.bodyMedium, color = TextoSuave)
                }
                else -> Lista(estado, alAbrir, enlaceDe, alCargarMas)
            }
        }
    }
}

@Composable
private fun Lista(
    estado: EstadoAvisos,
    alAbrir: (AvisoDto) -> Unit,
    enlaceDe: (AvisoDto) -> EnlaceAviso?,
    alCargarMas: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        estado.errorAccion?.let { error -> item(key = "error") { Aviso(textoDe(error)) } }
        items(estado.avisos, key = { it.id }) { aviso -> TarjetaAviso(aviso, alAbrir, enlaceDe(aviso)) }
        if (estado.hayMas) {
            item(key = "mas") {
                OutlinedButton(
                    onClick = alCargarMas,
                    enabled = !estado.cargandoMas,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(EtiquetasAvisos.CARGAR_MAS),
                ) { Text(stringResource(if (estado.cargandoMas) R.string.texto_cargando else R.string.accion_ver_anteriores)) }
            }
        }
    }
}

@Composable
private fun TarjetaAviso(aviso: AvisoDto, alAbrir: (AvisoDto) -> Unit, enlace: EnlaceAviso?) {
    val (icono, color) = iconoDe(aviso.tipo)
    val nuevo = stringResource(R.string.aviso_nuevo)
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { alAbrir(aviso) }
            .semantics { if (!aviso.leido) contentDescription = nuevo }
            .testTag(EtiquetasAvisos.aviso(aviso.id)),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.12f), modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(painterResource(icono), contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        aviso.titulo,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (aviso.leido) FontWeight.Normal else FontWeight.Bold,
                    )
                    if (!aviso.leido) {
                        // «Nuevo» con texto, no solo con color (AGENTS.md §6).
                        Text(
                            nuevo,
                            modifier = Modifier
                                .background(Verde, RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
                Text(aviso.mensaje, style = MaterialTheme.typography.bodyMedium)
                Text(fecha(aviso.creadoEn), style = MaterialTheme.typography.labelSmall, color = TextoSuave)
                enlace?.let {
                    TextButton(
                        onClick = it.ir,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(EtiquetasAvisos.enlace(aviso.id)),
                        contentPadding = PaddingValues(horizontal = 0.dp),
                    ) { Text(stringResource(it.texto), fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

private fun fecha(instante: String): String =
    runCatching { FORMATO.format(Instant.parse(instante)).replaceFirstChar { it.titlecase(LOCALE_EC) } }.getOrDefault("")

/** Ícono y color por tipo, con la paleta de los estados de reserva. */
private fun iconoDe(tipo: String): Pair<Int, Color> = when (tipo) {
    "PAGO_APROBADO", "SALDO_AGREGADO" -> R.drawable.ic_exito to Verde
    "COMPROBANTE_RECHAZADO", "RESERVA_EXPIRADA", "RESERVA_CANCELADA" -> R.drawable.ic_alerta to Rojo
    "POR_EXPIRAR", "ALERTA_CANCELACION", "RESERVA_POR_CERRAR" -> R.drawable.ic_alerta to Naranja
    "COMPROBANTE_POR_VERIFICAR" -> R.drawable.ic_comprobante to Violeta
    "RECORDATORIO_PARTIDO", "NUEVA_RESERVA" -> R.drawable.ic_agenda to Verde
    else -> R.drawable.ic_campana to Verde
}

@Preview(showSystemUi = true)
@Composable
private fun AvisosPreview() {
    CanchAppTheme {
        AvisosContenido(
            EstadoAvisos(
                cargando = false,
                noLeidos = 1,
                avisos = listOf(
                    AvisoDto(2, "PAGO_APROBADO", "Pago aprobado", "Tu reserva de la Cancha 1 mañana de 18:00 a 19:00 quedó pagada.", 9, "2026-11-28T20:05:00Z", false),
                    AvisoDto(1, "RECORDATORIO_PARTIDO", "Tu partido es pronto", "Cancha 1 hoy a las 18:00.", 8, "2026-11-27T21:00:00Z", true),
                ),
            ),
            enlaceDe = { EnlaceAviso(R.string.aviso_ver_reserva) {} },
        )
    }
}
