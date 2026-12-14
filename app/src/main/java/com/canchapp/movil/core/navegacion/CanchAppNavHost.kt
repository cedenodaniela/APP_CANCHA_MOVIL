package com.canchapp.movil.core.navegacion

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.canchapp.movil.admin.agenda.AgendaScreen
import com.canchapp.movil.admin.ajustes.AjustesScreen
import com.canchapp.movil.admin.reportes.ReportesScreen
import com.canchapp.movil.R
import com.canchapp.movil.avisos.AvisosScreen
import com.canchapp.movil.avisos.EnlaceAviso
import com.canchapp.movil.avisos.push.Push
import com.canchapp.movil.ui.componentes.BotonMenu
import com.canchapp.movil.admin.canchas.CanchaFormularioScreen
import com.canchapp.movil.admin.comprobantes.ComprobantesScreen
import com.canchapp.movil.admin.canchas.CanchasScreen
import com.canchapp.movil.auth.login.LoginScreen
import com.canchapp.movil.auth.recuperacion.RecuperarScreen
import com.canchapp.movil.auth.recuperacion.RestablecerScreen
import com.canchapp.movil.auth.registro.RegistroScreen
import com.canchapp.movil.cliente.misreservas.MisReservasScreen
import com.canchapp.movil.cliente.pago.PagoScreen
import com.canchapp.movil.cliente.reservar.ConfirmarReservaScreen
import com.canchapp.movil.cliente.reservar.DisponibilidadScreen
import com.canchapp.movil.core.sesion.EstadoSesion
import com.canchapp.movil.core.sesion.Rol
import com.canchapp.movil.perfil.BotonVolverPerfil
import com.canchapp.movil.perfil.PerfilScreen
import com.canchapp.movil.ui.componentes.MenuAdministrador
import com.canchapp.movil.ui.componentes.MenuCliente
import com.canchapp.movil.ui.componentes.NavegacionCliente
import com.canchapp.movil.ui.componentes.SeccionCliente
import com.canchapp.movil.ui.componentes.SeccionAdministrador

/**
 * Navegación de la app con protección por rol (RF-01).
 *
 * - Sin sesión: inicio de sesión.
 * - Con sesión: la pantalla de inicio de su rol. Si la sesión se cierra (por «Salir» o porque el
 *   backend respondió 401), vuelve sola al inicio de sesión.
 *
 * La autorización real la hace el backend en cada endpoint (RNF-02); esto solo evita mostrar
 * pantallas que no corresponden al usuario.
 *
 * El enlace de recuperación del correo (RF-02) llega como [tokenRestablecer] desde `MainActivity`,
 * y no como deep link del grafo: la navegación por sesión limpia la pila al arrancar y lo borraría.
 * Se abre después de esa navegación.
 *
 * @param tokenRestablecer token del enlace `canchapp://restablecer-contrasena?token=…`, si se abrió uno
 * @param alUsarToken avisa que el enlace ya se abrió, para no abrirlo otra vez
 * @param abrirAvisos se tocó una notificación push (RF-16): se abre «Avisos» del rol con sesión
 */
/** Clave con la que el registro le pasa al login el correo de la cuenta creada. */
private const val CLAVE_CORREO_REGISTRADO = "correo_registrado"

@Composable
fun CanchAppNavHost(
    tokenRestablecer: String? = null,
    alUsarToken: () -> Unit = {},
    abrirAvisos: Boolean = false,
    alAbrirAvisos: () -> Unit = {},
    viewModel: NavegacionViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val noLeidos by viewModel.noLeidos.collectAsStateWithLifecycle()
    // Sobrevive a cerrar la sesión y a rotar la pantalla hasta que el login muestre el aviso.
    var contrasenaRestablecida by rememberSaveable { mutableStateOf(false) }

    if (estado is EstadoSesion.Cargando) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val navController = rememberNavController()
    val inicio = (estado as? EstadoSesion.Activa)?.let { destinoInicio(it.sesion.usuario.rol) } ?: Destino.InicioSesion

    LaunchedEffect(estado) {
        val destino = (estado as? EstadoSesion.Activa)?.let { destinoInicio(it.sesion.usuario.rol) } ?: Destino.InicioSesion
        navController.navigate(destino) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }

    LaunchedEffect(tokenRestablecer) {
        tokenRestablecer?.let { token ->
            navController.navigate(Destino.Restablecer(token)) { launchSingleTop = true }
            alUsarToken()
        }
    }

    val nombre = (estado as? EstadoSesion.Activa)?.sesion?.usuario?.nombre.orEmpty()
    val usuarioId = (estado as? EstadoSesion.Activa)?.sesion?.usuario?.id

    // RF-16: desde Android 13 los push necesitan permiso. Se pide al entrar, solo si hay push configurado.
    val contexto = LocalContext.current
    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(usuarioId) {
        if (usuarioId != null && Push.activo && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // La insignia de avisos se actualiza al cambiar de pantalla y al volver a la app desde el fondo.
    val entradaActual by navController.currentBackStackEntryAsState()
    LaunchedEffect(entradaActual?.id) { viewModel.actualizarAvisos() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.actualizarAvisos() }

    // RF-16: al tocar una notificación se abren los avisos del rol con sesión.
    LaunchedEffect(abrirAvisos, estado) {
        val activa = estado as? EstadoSesion.Activa ?: return@LaunchedEffect
        if (!abrirAvisos) return@LaunchedEffect
        val destino = if (activa.sesion.usuario.rol == Rol.ADMINISTRADOR) Destino.AvisosAdministrador else Destino.AvisosCliente
        navController.navigate(destino) { launchSingleTop = true }
        alAbrirAvisos()
    }

    /**
     * Cambia de sección desde la barra inferior del cliente. «Reservar» es la base: «Mis reservas» se
     * abre encima y «atrás» vuelve a Reservar.
     */
    fun irACliente(seccion: SeccionCliente) {
        when (seccion) {
            SeccionCliente.RESERVAR -> navController.popBackStack<Destino.Reservar>(inclusive = false)
            SeccionCliente.MIS_RESERVAS -> navController.navigate(Destino.MisReservas) {
                popUpTo<Destino.Reservar>()
                launchSingleTop = true
            }
            SeccionCliente.AVISOS -> navController.navigate(Destino.AvisosCliente) {
                popUpTo<Destino.Reservar>()
                launchSingleTop = true
            }
        }
    }

    /** «Mi perfil» del cliente se abre encima de la sección actual; «atrás» vuelve a ella (RF-24). */
    fun abrirPerfilCliente() {
        navController.navigate(Destino.PerfilCliente) { launchSingleTop = true }
    }

    /**
     * Cambia de sección desde el menú del administrador. La Agenda es la base: las otras secciones
     * se abren encima de ella, sin apilarse entre sí, y «atrás» siempre vuelve a la Agenda.
     */
    fun irA(seccion: SeccionAdministrador) {
        val destino: Destino = when (seccion) {
            SeccionAdministrador.AGENDA -> Destino.Agenda
            SeccionAdministrador.COMPROBANTES -> Destino.Comprobantes
            SeccionAdministrador.CANCHAS -> Destino.Canchas
            SeccionAdministrador.REPORTES -> Destino.Reportes
            SeccionAdministrador.AVISOS -> Destino.AvisosAdministrador
            SeccionAdministrador.AJUSTES -> Destino.Ajustes
            SeccionAdministrador.PERFIL -> Destino.PerfilAdministrador
        }
        if (destino == Destino.Agenda) {
            navController.popBackStack<Destino.Agenda>(inclusive = false)
        } else {
            navController.navigate(destino) {
                popUpTo<Destino.Agenda>()
                launchSingleTop = true
            }
        }
    }

    NavHost(navController = navController, startDestination = inicio) {
        composable<Destino.InicioSesion> { entrada ->
            // El registro deja aquí el correo de la cuenta creada para confirmarla en el login.
            val correoRegistrado by entrada.savedStateHandle
                .getStateFlow<String?>(CLAVE_CORREO_REGISTRADO, null)
                .collectAsStateWithLifecycle()
            LoginScreen(
                alCrearCuenta = { navController.navigate(Destino.Registro) { launchSingleTop = true } },
                correoRegistrado = correoRegistrado,
                alMostrarRegistro = { entrada.savedStateHandle[CLAVE_CORREO_REGISTRADO] = null },
                alOlvideContrasena = { email ->
                    navController.navigate(Destino.Recuperar(email)) { launchSingleTop = true }
                },
                contrasenaRestablecida = contrasenaRestablecida,
                alMostrarRestablecida = { contrasenaRestablecida = false },
            )
        }
        composable<Destino.Recuperar> { entrada ->
            RecuperarScreen(
                correoInicial = entrada.toRoute<Destino.Recuperar>().email,
                alVolver = {
                    if (navController.previousBackStackEntry != null) {
                        navController.popBackStack()
                    } else {
                        navController.navigate(Destino.InicioSesion) {
                            popUpTo(navController.graph.id) { inclusive = true }
                        }
                    }
                },
            )
        }
        composable<Destino.Restablecer> { entrada ->
            RestablecerScreen(
                token = entrada.toRoute<Destino.Restablecer>().token,
                alRestablecida = {
                    contrasenaRestablecida = true
                    if (estado is EstadoSesion.Activa) {
                        // Con la contraseña nueva se vuelve a iniciar sesión; la navegación por sesión
                        // lleva sola al login.
                        viewModel.cerrarSesion()
                    } else {
                        navController.navigate(Destino.InicioSesion) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
                alPedirEnlace = {
                    navController.navigate(Destino.Recuperar()) {
                        popUpTo<Destino.Restablecer> { inclusive = true }
                    }
                },
            )
        }
        composable<Destino.Registro> {
            RegistroScreen(
                alCuentaCreada = { email ->
                    navController.previousBackStackEntry?.savedStateHandle?.set(CLAVE_CORREO_REGISTRADO, email)
                    navController.popBackStack()
                },
                alIniciarSesion = { navController.popBackStack() },
            )
        }
        // Reservar y Mis reservas se actualizan solas al volver a verse (AlVolverAPantalla).
        composable<Destino.Reservar> {
            MenuCliente(nombre, viewModel::cerrarSesion, ::abrirPerfilCliente) { abrirMenu ->
            NavegacionCliente(SeccionCliente.RESERVAR, ::irACliente, noLeidos) {
                DisponibilidadScreen(
                    alAbrirMenu = abrirMenu,
                    alPagar = { id -> navController.navigate(Destino.Pago(id)) { launchSingleTop = true } },
                    alContinuar = { canchaId, fecha, bloques ->
                        navController.navigate(Destino.ConfirmarReserva(canchaId, fecha, bloques)) { launchSingleTop = true }
                    },
                )
            }
            }
        }
        composable<Destino.MisReservas> {
            MenuCliente(nombre, viewModel::cerrarSesion, ::abrirPerfilCliente) { abrirMenu ->
            NavegacionCliente(SeccionCliente.MIS_RESERVAS, ::irACliente, noLeidos) {
                MisReservasScreen(
                    alAbrir = { id -> navController.navigate(Destino.Pago(id)) { launchSingleTop = true } },
                    alIrAReservar = { irACliente(SeccionCliente.RESERVAR) },
                    alAbrirMenu = abrirMenu,
                )
            }
            }
        }
        composable<Destino.ConfirmarReserva> { entrada ->
            val destino = entrada.toRoute<Destino.ConfirmarReserva>()
            ConfirmarReservaScreen(
                canchaId = destino.canchaId,
                fecha = destino.fecha,
                bloques = destino.bloques,
                alVolver = { navController.popBackStack() },
                alElegirOtroHorario = { navController.popBackStack() },
                alPagar = { id ->
                    // La confirmación sale de la pila: desde el pago, Atrás vuelve a la disponibilidad.
                    navController.navigate(Destino.Pago(id)) {
                        popUpTo<Destino.Reservar> { inclusive = false }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable<Destino.Pago> { entrada ->
            // Al volver, la pantalla de origen (Reservar o Mis reservas) se actualiza sola.
            val volver: () -> Unit = { navController.popBackStack() }
            PagoScreen(
                reservaId = entrada.toRoute<Destino.Pago>().reservaId,
                alVolver = volver,
                alTerminar = volver,
            )
        }
        composable<Destino.Agenda> {
            MenuAdministrador(SeccionAdministrador.AGENDA, nombre, ::irA, viewModel::cerrarSesion, noLeidos) { abrirMenu ->
                AgendaScreen(alAbrirMenu = abrirMenu)
            }
        }
        composable<Destino.Comprobantes> {
            MenuAdministrador(SeccionAdministrador.COMPROBANTES, nombre, ::irA, viewModel::cerrarSesion, noLeidos) { abrirMenu ->
                ComprobantesScreen(alAbrirMenu = abrirMenu)
            }
        }
        composable<Destino.Canchas> {
            MenuAdministrador(SeccionAdministrador.CANCHAS, nombre, ::irA, viewModel::cerrarSesion, noLeidos) { abrirMenu ->
                CanchasScreen(
                    alAbrirMenu = abrirMenu,
                    alNueva = { navController.navigate(Destino.CanchaFormulario()) },
                    alEditar = { id -> navController.navigate(Destino.CanchaFormulario(id)) },
                )
            }
        }
        composable<Destino.CanchaFormulario> { entrada ->
            val id = entrada.toRoute<Destino.CanchaFormulario>().id
            CanchaFormularioScreen(
                id = id.takeIf { it > 0 },
                alVolver = { navController.popBackStack() },
                alGuardada = { navController.popBackStack() },
            )
        }
        composable<Destino.AvisosCliente> {
            MenuCliente(nombre, viewModel::cerrarSesion, ::abrirPerfilCliente) { abrirMenu ->
            NavegacionCliente(SeccionCliente.AVISOS, ::irACliente, noLeidos) {
                AvisosScreen(
                    navegacion = { BotonMenu(abrirMenu) },
                    enlaceDe = { aviso ->
                        if (aviso.reservaId != null) EnlaceAviso(R.string.aviso_ver_reserva) { irACliente(SeccionCliente.MIS_RESERVAS) } else null
                    },
                )
            }
            }
        }
        composable<Destino.AvisosAdministrador> {
            MenuAdministrador(SeccionAdministrador.AVISOS, nombre, ::irA, viewModel::cerrarSesion, noLeidos) { abrirMenu ->
                AvisosScreen(
                    navegacion = { BotonMenu(abrirMenu) },
                    enlaceDe = { aviso ->
                        when (aviso.tipo) {
                            "COMPROBANTE_POR_VERIFICAR", "ALERTA_CANCELACION" ->
                                EnlaceAviso(R.string.aviso_ver_comprobantes) { irA(SeccionAdministrador.COMPROBANTES) }
                            "NUEVA_RESERVA", "RESERVA_CANCELADA", "RESERVA_POR_CERRAR" ->
                                EnlaceAviso(R.string.aviso_ver_agenda) { irA(SeccionAdministrador.AGENDA) }
                            else -> null
                        }
                    },
                )
            }
        }
        composable<Destino.Reportes> {
            MenuAdministrador(SeccionAdministrador.REPORTES, nombre, ::irA, viewModel::cerrarSesion, noLeidos) { abrirMenu ->
                ReportesScreen(alAbrirMenu = abrirMenu)
            }
        }
        composable<Destino.PerfilCliente> {
            PerfilScreen(navegacion = { BotonVolverPerfil { navController.popBackStack() } })
        }
        composable<Destino.PerfilAdministrador> {
            MenuAdministrador(SeccionAdministrador.PERFIL, nombre, ::irA, viewModel::cerrarSesion, noLeidos) { abrirMenu ->
                PerfilScreen(navegacion = { BotonMenu(abrirMenu) })
            }
        }
        composable<Destino.Ajustes> {
            MenuAdministrador(SeccionAdministrador.AJUSTES, nombre, ::irA, viewModel::cerrarSesion, noLeidos) { abrirMenu ->
                AjustesScreen(alAbrirMenu = abrirMenu)
            }
        }
    }
}
