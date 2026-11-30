package com.canchapp.movil.cliente.reservar.data

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import retrofit2.Retrofit
import retrofit2.create
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Disponibilidad de las canchas contra el backend (RF-06).
 *
 * No repite reglas: si un bloque está ocupado o una fecha no se puede consultar, lo dice el backend y
 * la pantalla lo muestra.
 */
@Singleton
class DisponibilidadRepository @Inject constructor(
    private val api: DisponibilidadApi,
) {

    /** Bloques de las canchas activas. `fecha` en `null` para hoy. */
    suspend fun consultar(fecha: LocalDate?): Result<DisponibilidadDto> =
        try {
            Result.success(api.disponibilidad(fecha?.toString()))
        } catch (cancelada: CancellationException) {
            throw cancelada
        } catch (error: Exception) {
            Result.failure(error)
        }
}

@Module
@InstallIn(SingletonComponent::class)
object ModuloDisponibilidad {

    @Provides
    @Singleton
    fun disponibilidadApi(retrofit: Retrofit): DisponibilidadApi = retrofit.create()
}
