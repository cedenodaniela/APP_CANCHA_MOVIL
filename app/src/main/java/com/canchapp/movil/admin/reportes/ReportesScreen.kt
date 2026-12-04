package com.canchapp.movil.admin.reportes

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.canchapp.movil.R
import com.canchapp.movil.admin.reportes.data.ConteosDto
import com.canchapp.movil.admin.reportes.data.DiaDto
import com.canchapp.movil.admin.reportes.data.InasistenteDto
import com.canchapp.movil.admin.reportes.data.IngresosDto
import com.canchapp.movil.admin.reportes.data.OcupacionCanchaDto
import com.canchapp.movil.admin.reportes.data.OcupacionDto
import com.canchapp.movil.admin.reportes.data.OcupacionFranjaDto
import com.canchapp.movil.admin.reportes.data.ReporteDto
import com.canchapp.movil.ui.componentes.AlVolverAPantalla
import com.canchapp.movil.ui.componentes.Aviso
import com.canchapp.movil.ui.componentes.DeslizarParaActualizar
import com.canchapp.movil.ui.componentes.BotonMenu
import com.canchapp.movil.ui.componentes.textoDe
import com.canchapp.movil.ui.theme.Borde
import com.canchapp.movil.ui.theme.CanchAppTheme
import com.canchapp.movil.ui.theme.Rojo
import com.canchapp.movil.ui.theme.TextoSuave
import com.canchapp.movil.ui.theme.Verde
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.canchapp.movil.ui.theme.NegroAzulado

/** Etiquetas para las pruebas de pantalla. */
object EtiquetasReportes {
    const val REINTENTAR = "reportes_reintentar"
    fun periodo(p: Periodo) = "reportes_periodo_${p.name}"
}

private val LOCALE_EC: Locale = Locale.forLanguageTag("es-EC")
private val FORMATO_CORTO = DateTimeFormatter.ofPattern("d MMM", LOCALE_EC)
private val FORMATO_DIA = DateTimeFormatter.ofPattern("EEE d MMM", LOCALE_EC)

/**
 * Pantalla 11 · Reportes (RF-17).
 *
 * Ocupación (total y por cancha), ingresos cobrados con el saldo a favor aparte, reservas por resultado
 * y el detalle por día, del periodo elegido. Los números los calcula el backend.
 */
@Composable
fun ReportesScreen(alAbrirMenu: () -> Unit, viewModel: ReportesViewModel = hiltViewModel()) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    AlVolverAPantalla(viewModel::alVolver)
    ReportesContenido(estado, alAbrirMenu, viewModel::elegir, viewModel::recargar, viewModel::refrescar)
}

/** Reportes sin estado propio: se prueba y se previsualiza con cualquier [EstadoReportes]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportesContenido(
    estado: EstadoReportes,
    alAbrirMenu: () -> Unit = {},
    alElegir: (Periodo) -> Unit = {},
    alReintentar: () -> Unit = {},
    alRefrescar: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.titulo_reportes)) },
                navigationIcon = { BotonMenu(alAbrirMenu) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NegroAzulado,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { relleno ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(relleno),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SelectorPeriodo(estado, alElegir)
            val reporte = estado.reporte
            DeslizarParaActualizar(estado.refrescando, alRefrescar, Modifier.fillMaxSize()) {
            when {
                estado.cargando && reporte == null -> Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) {
                    CircularProgressIndicator()
                }
                estado.error != null -> Column(
                    Modifier
                        .widthIn(max = 560.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Aviso(textoDe(estado.error))
                    OutlinedButton(
                        onClick = alReintentar,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag(EtiquetasReportes.REINTENTAR),
                    ) { Text(stringResource(R.string.accion_reintentar)) }
                }
                reporte != null -> Reporte(reporte, estado.cargando)
            }
            }
        }
    }
}

@Composable
private fun SelectorPeriodo(estado: EstadoReportes, alElegir: (Periodo) -> Unit) {
    Row(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Periodo.entries.forEach { p ->
            FilterChip(
                selected = p == estado.periodo,
                onClick = { alElegir(p) },
                enabled = estado.hoy != null,
                label = { Text(stringResource(textoPeriodo(p))) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(EtiquetasReportes.periodo(p)),
            )
        }
    }
}

private fun textoPeriodo(p: Periodo) = when (p) {
    Periodo.HOY -> R.string.periodo_hoy
    Periodo.SIETE_DIAS -> R.string.periodo_siete_dias
    Periodo.ESTE_MES -> R.string.periodo_este_mes
    Periodo.MES_ANTERIOR -> R.string.periodo_mes_anterior
}

@Composable
private fun Reporte(reporte: ReporteDto, actualizando: Boolean) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "rango") {
            val desde = LocalDate.parse(reporte.desde)
            val hasta = LocalDate.parse(reporte.hasta)
            Column {
                Text(
                    if (desde == hasta) desde.format(FORMATO_DIA) else
                        stringResource(R.string.reporte_rango, desde.format(FORMATO_CORTO), hasta.format(FORMATO_CORTO)),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (actualizando) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
            }
        }
        item(key = "ocupacion") { TarjetaOcupacion(reporte.ocupacion, reporte.porFranja, reporte.porCancha) }
        item(key = "ingresos") { TarjetaIngresos(reporte.ingresos) }
        item(key = "reservas") { TarjetaReservas(reporte.reservas, reporte.inasistentes) }
        if (reporte.porDia.size > 1) {
            item(key = "titulo_dias") {
                Text(stringResource(R.string.reporte_por_dia), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            items(reporte.porDia, key = { it.fecha }) { FilaDia(it) }
        }
    }
}

@Composable
private fun Tarjeta(titulo: String, contenido: @Composable () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleSmall, color = TextoSuave)
            contenido()
        }
    }
}

@Composable
private fun TarjetaOcupacion(ocupacion: OcupacionDto, porFranja: List<OcupacionFranjaDto>, porCancha: List<OcupacionCanchaDto>) {
    Tarjeta(stringResource(R.string.reporte_ocupacion)) {
        Text(stringResource(R.string.reporte_porcentaje, ocupacion.porcentaje), style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold, color = Verde)
        Text(stringResource(R.string.reporte_horas, ocupacion.horasReservadas, ocupacion.horasDisponibles),
            style = MaterialTheme.typography.bodyMedium, color = TextoSuave)
        porFranja.forEach { f ->
            Fila(stringResource(R.string.reporte_franja, f.inicio, f.fin), stringResource(R.string.reporte_porcentaje, f.ocupacion.porcentaje))
        }
        porCancha.forEach { c ->
            HorizontalDivider(color = Borde)
            Fila(c.nombre, stringResource(R.string.reporte_porcentaje, c.ocupacion.porcentaje))
            Barra(c.ocupacion)
            Text(stringResource(R.string.reporte_horas, c.ocupacion.horasReservadas, c.ocupacion.horasDisponibles),
                style = MaterialTheme.typography.bodySmall, color = TextoSuave)
            c.porFranja.forEach { f ->
                Text(
                    stringResource(R.string.reporte_franja_detalle, f.inicio, f.fin, f.ocupacion.porcentaje),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextoSuave,
                )
            }
        }
    }
}

/** El porcentaje lo calcula el backend; la barra solo lo dibuja. */
@Composable
private fun Barra(ocupacion: OcupacionDto) {
    LinearProgressIndicator(
        progress = { (ocupacion.porcentaje.toFloatOrNull() ?: 0f) / 100f },
        modifier = Modifier.fillMaxWidth(),
        color = Verde,
        trackColor = Borde,
    )
}

@Composable
private fun TarjetaIngresos(ingresos: IngresosDto) {
    Tarjeta(stringResource(R.string.reporte_ingresos)) {
        Text(stringResource(R.string.reporte_dinero, ingresos.cobrado), style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold, color = Verde)
        Text(stringResource(R.string.reporte_cobrado), style = MaterialTheme.typography.bodyMedium, color = TextoSuave)
        Fila(stringResource(R.string.reporte_transferencias), stringResource(R.string.reporte_dinero, ingresos.transferencias))
        Fila(stringResource(R.string.reporte_efectivo), stringResource(R.string.reporte_dinero, ingresos.efectivo))
        HorizontalDivider(color = Borde)
        Fila(stringResource(R.string.reporte_saldo_aplicado), stringResource(R.string.reporte_dinero, ingresos.saldoAplicado))
        Text(stringResource(R.string.reporte_saldo_aplicado_ayuda), style = MaterialTheme.typography.bodySmall, color = TextoSuave)
    }
}

@Composable
private fun TarjetaReservas(conteos: ConteosDto, inasistentes: List<InasistenteDto>) {
    Tarjeta(stringResource(R.string.reporte_reservas)) {
        Fila(stringResource(R.string.reporte_pagadas), conteos.pagadas.toString())
        Fila(stringResource(R.string.reporte_canceladas), conteos.canceladas.toString())
        if (conteos.canceladas > 0) {
            Text(stringResource(R.string.reporte_saldo_cancelaciones, conteos.saldoPorCancelaciones),
                style = MaterialTheme.typography.bodySmall, color = TextoSuave)
        }
        Fila(stringResource(R.string.reporte_expiradas), conteos.expiradas.toString())
        Fila(stringResource(R.string.reporte_rechazadas), conteos.rechazadas.toString())
        Fila(stringResource(R.string.reporte_inasistencias), conteos.inasistencias.toString(),
            colorValor = if (conteos.inasistencias > 0) Rojo else null)
        if (inasistentes.isNotEmpty()) {
            HorizontalDivider(color = Borde)
            Text(stringResource(R.string.reporte_clientes_inasistencias), style = MaterialTheme.typography.titleSmall)
            inasistentes.forEach { c ->
                Column {
                    Fila(c.nombre, pluralStringResource(R.plurals.reporte_veces, c.inasistencias, c.inasistencias))
                    c.telefono?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextoSuave) }
                }
            }
        }
    }
}

@Composable
private fun FilaDia(dia: DiaDto) {
    Column {
        Fila(
            LocalDate.parse(dia.fecha).format(FORMATO_DIA).replaceFirstChar { it.titlecase(LOCALE_EC) },
            stringResource(R.string.reporte_dia, dia.horasReservadas, dia.cobrado),
        )
        HorizontalDivider(Modifier.padding(top = 8.dp), color = Borde)
    }
}

@Composable
private fun Fila(etiqueta: String, valor: String, colorValor: androidx.compose.ui.graphics.Color? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(etiqueta, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(valor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
            color = colorValor ?: MaterialTheme.colorScheme.onSurface)
    }
}

@Preview(showSystemUi = true)
@Composable
private fun ReportesPreview() {
    val o = OcupacionDto("196.0", "58.5", "29.8")
    CanchAppTheme {
        ReportesContenido(
            EstadoReportes(
                cargando = false,
                hoy = LocalDate.of(2026, 11, 28),
                reporte = ReporteDto(
                    "2026-11-22", "2026-11-28", o,
                    listOf(
                        OcupacionCanchaDto(1, "Cancha 1", o, listOf(OcupacionFranjaDto("10:00", "18:00", OcupacionDto("56.0", "12.0", "21.4")))),
                        OcupacionCanchaDto(2, "Cancha 2", OcupacionDto("98.0", "20.0", "20.4")),
                    ),
                    listOf(OcupacionFranjaDto("10:00", "18:00", OcupacionDto("112.0", "20.0", "17.9")), OcupacionFranjaDto("18:00", "24:00", OcupacionDto("84.0", "38.5", "45.8"))),
                    IngresosDto("820.00", "410.00", "1230.00", "45.00"),
                    ConteosDto(52, 4, "90.00", 3, 1, 2),
                    listOf(DiaDto("2026-11-27", "9.5", "212.50"), DiaDto("2026-11-28", "11.0", "250.00")),
                    listOf(InasistenteDto(7, "Ana Mera", "0991234567", 2)),
                ),
            ),
        )
    }
}
