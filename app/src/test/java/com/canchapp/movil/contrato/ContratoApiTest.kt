package com.canchapp.movil.contrato

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.serializer
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Test
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Query
import java.io.File
import java.lang.reflect.Method
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.lang.reflect.WildcardType

/**
 * Contrato de la API (app_cancha/AGENTS.md §4): la app se valida contra el `openapi.json` que publica
 * APP_CANCHA_BACKEND. Un cambio del backend que rompa a la app se detecta aquí, en el Pull Request.
 *
 * Por cada método de las interfaces Retrofit de la app comprueba que:
 * - la ruta y el verbo existen en el contrato;
 * - cada `@Query` es un parámetro de esa operación;
 * - cada campo de los DTO de respuesta y de `@Body` existe en el esquema del backend (también los
 *   anidados), así un campo renombrado no queda en silencio con su valor por defecto.
 *
 * El contrato se lee de la propiedad `canchapp.contrato` (en CI, el del backend descargado; en local, el
 * de la carpeta hermana `APP_CANCHA_BACKEND`). Si no está, la prueba se omite en local y falla en CI.
 */
class ContratoApiTest {

    private val prefijo = "/api/v1/"

    @Test
    fun `dadas las interfaces Retrofit de la app, cuando se comparan con el contrato del backend, entonces todo existe`() {
        val contrato = leerContrato() ?: return
        val interfaces = interfacesRetrofit()
        assertTrue("Se esperaban al menos 10 interfaces Retrofit y se encontraron ${interfaces.size}", interfaces.size >= 10)

        val errores = mutableListOf<String>()
        for (api in interfaces) {
            for (metodo in api.declaredMethods) {
                val (verbo, ruta) = rutaDe(metodo) ?: continue
                val donde = "${api.simpleName}.${metodo.name} ($verbo $ruta)"
                val operacion = operacion(contrato, verbo, ruta)
                if (operacion == null) {
                    errores += "$donde: la ruta no existe en el contrato"
                    continue
                }
                errores += consultasQueFaltan(metodo, operacion).map { "$donde: el parámetro «$it» no existe" }
                tipoRespuesta(metodo)?.let { tipo ->
                    esquemaRespuesta(operacion)?.let { esquema ->
                        comparar(descriptor(tipo), esquema, contrato, "$donde respuesta", errores, mutableSetOf())
                    }
                }
                if (metodo.getAnnotation(Multipart::class.java) == null) {
                    cuerpo(metodo)?.let { tipo ->
                        val esquema = operacion["requestBody"]?.jsonObject?.get("content")?.jsonObject?.values?.firstOrNull()
                            ?.jsonObject?.get("schema")?.jsonObject
                        if (esquema == null) {
                            errores += "$donde: el backend no espera cuerpo"
                        } else {
                            comparar(descriptor(tipo), esquema, contrato, "$donde cuerpo", errores, mutableSetOf())
                        }
                    }
                }
            }
        }
        if (errores.isNotEmpty()) fail("La app no coincide con el contrato del backend:\n- " + errores.joinToString("\n- "))
    }

    // --- Contrato

    private fun leerContrato(): JsonObject? {
        val ruta = System.getProperty("canchapp.contrato").orEmpty()
        val archivo = File(ruta)
        val obligatorio = System.getProperty("canchapp.contrato.obligatorio").toBoolean()
        if (ruta.isBlank() || !archivo.isFile) {
            if (obligatorio) fail("No se encontró el contrato del backend en «$ruta»")
            assumeTrue("Sin contrato del backend en «$ruta»: se omite en local", false)
            return null
        }
        return Json.parseToJsonElement(archivo.readText()).jsonObject
    }

    /** La operación del contrato para ese verbo y ruta; los nombres de `{parámetros}` no importan. */
    private fun operacion(contrato: JsonObject, verbo: String, ruta: String): JsonObject? {
        val buscada = normalizar(prefijo + ruta.trimStart('/'))
        val rutas = contrato["paths"]!!.jsonObject
        val coincidente = rutas.keys.firstOrNull { normalizar(it) == buscada } ?: return null
        return rutas[coincidente]!!.jsonObject[verbo]?.jsonObject
    }

    private fun normalizar(ruta: String) = ruta.replace(Regex("\\{[^}]+}"), "{}").trimEnd('/')

    private fun consultasQueFaltan(metodo: Method, operacion: JsonObject): List<String> {
        val parametros = operacion["parameters"]?.jsonArray.orEmpty()
            .map { it.jsonObject }
            .filter { it["in"]?.jsonPrimitive?.content == "query" }
            .map { it["name"]!!.jsonPrimitive.content }
            .toSet()
        return metodo.parameterAnnotations.flatMap { it.toList() }.filterIsInstance<Query>()
            .map { it.value }
            .filter { it !in parametros }
    }

    private fun esquemaRespuesta(operacion: JsonObject): JsonObject? {
        val respuestas = operacion["responses"]?.jsonObject ?: return null
        val ok = respuestas["200"] ?: respuestas["201"] ?: return null
        return ok.jsonObject["content"]?.jsonObject?.values?.firstOrNull()?.jsonObject?.get("schema")?.jsonObject
    }

    private fun resolver(esquema: JsonObject, contrato: JsonObject): JsonObject {
        val ref = esquema["\$ref"]?.jsonPrimitive?.content ?: return esquema
        val nombre = ref.substringAfterLast('/')
        return contrato["components"]!!.jsonObject["schemas"]!!.jsonObject[nombre]!!.jsonObject
    }

    // --- Comparación de los DTO de kotlinx.serialization con los esquemas

    @OptIn(ExperimentalSerializationApi::class)
    private fun comparar(
        dto: SerialDescriptor,
        esquemaCrudo: JsonObject,
        contrato: JsonObject,
        donde: String,
        errores: MutableList<String>,
        visitados: MutableSet<String>,
    ) {
        val esquema = resolver(esquemaCrudo, contrato)
        when (dto.kind) {
            StructureKind.LIST -> {
                val items = esquema["items"]?.jsonObject
                if (items == null) errores += "$donde: la app espera una lista y el backend no la envía"
                else comparar(dto.getElementDescriptor(0), items, contrato, "$donde[]", errores, visitados)
            }
            StructureKind.CLASS -> {
                if (!visitados.add(dto.serialName + "@" + donde)) return
                val propiedades = esquema["properties"]?.jsonObject
                if (propiedades == null) {
                    errores += "$donde: la app espera un objeto (${dto.serialName.substringAfterLast('.')})"
                    return
                }
                for (i in 0 until dto.elementsCount) {
                    val nombre = dto.getElementName(i)
                    val propiedad = propiedades[nombre]?.jsonObject
                    if (propiedad == null) {
                        errores += "$donde: el campo «$nombre» de ${dto.serialName.substringAfterLast('.')} no existe en el backend"
                    } else {
                        comparar(dto.getElementDescriptor(i), propiedad, contrato, "$donde.$nombre", errores, visitados)
                    }
                }
            }
            is PrimitiveKind, StructureKind.MAP, StructureKind.OBJECT -> Unit
            else -> Unit
        }
    }

    private fun descriptor(tipo: Type): SerialDescriptor = serializer(tipo).descriptor

    // --- Reflexión sobre Retrofit

    private fun rutaDe(metodo: Method): Pair<String, String>? {
        metodo.getAnnotation(GET::class.java)?.let { return "get" to it.value }
        metodo.getAnnotation(POST::class.java)?.let { return "post" to it.value }
        metodo.getAnnotation(PUT::class.java)?.let { return "put" to it.value }
        metodo.getAnnotation(DELETE::class.java)?.let { return "delete" to it.value }
        metodo.getAnnotation(PATCH::class.java)?.let { return "patch" to it.value }
        return null
    }

    /**
     * El tipo que devuelve una función `suspend`: Java la ve con un último parámetro
     * `Continuation<? super T>`. `Unit`, `ResponseBody` y `Response` sin cuerpo no se comparan.
     */
    private fun tipoRespuesta(metodo: Method): Type? {
        val continuacion = metodo.genericParameterTypes.lastOrNull() as? ParameterizedType ?: return null
        var tipo = continuacion.actualTypeArguments[0]
        if (tipo is WildcardType) tipo = tipo.lowerBounds.firstOrNull() ?: return null
        if (tipo is ParameterizedType && (tipo.rawType as Class<*>).name == "retrofit2.Response") {
            tipo = tipo.actualTypeArguments[0]
        }
        val crudo = (tipo as? ParameterizedType)?.rawType ?: tipo
        if (crudo == Unit::class.java || (crudo as? Class<*>)?.name in setOf("okhttp3.ResponseBody", "java.lang.Object")) return null
        return tipo
    }

    private fun cuerpo(metodo: Method): Type? {
        metodo.parameterAnnotations.forEachIndexed { i, anotaciones ->
            if (anotaciones.any { it is Body }) return metodo.genericParameterTypes[i]
        }
        return null
    }

    /** Todas las interfaces de la app con métodos de Retrofit, buscadas en las clases compiladas. */
    private fun interfacesRetrofit(): List<Class<*>> {
        val cargador = javaClass.classLoader!!
        // Las clases de la app pueden estar en carpetas o en un .jar, según la versión de AGP.
        val rutas = System.getProperty("java.class.path").split(File.pathSeparator).map(::File)
        return rutas
            .flatMap { entrada ->
                when {
                    entrada.isDirectory -> entrada.walkTopDown()
                        .filter { it.isFile && it.name.endsWith("Api.class") }
                        .map { it.relativeTo(entrada).invariantSeparatorsPath }
                        .toList()
                    entrada.isFile && entrada.name.endsWith(".jar") -> runCatching {
                        java.util.jar.JarFile(entrada).use { jar ->
                            jar.entries().toList().map { it.name }.filter { it.endsWith("Api.class") }
                        }
                    }.getOrDefault(emptyList())
                    else -> emptyList()
                }
            }
            .filter { it.startsWith("com/canchapp/movil/") }
            .map { it.removeSuffix(".class").replace('/', '.') }
            .distinct()
            .mapNotNull { nombre -> runCatching { Class.forName(nombre, false, cargador) }.getOrNull() }
            .filter { clase -> clase.isInterface && clase.declaredMethods.any { rutaDe(it) != null } }
    }
}
