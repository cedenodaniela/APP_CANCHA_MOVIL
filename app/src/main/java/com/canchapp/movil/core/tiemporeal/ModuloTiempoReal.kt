package com.canchapp.movil.core.tiemporeal

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Une el tiempo real (RNF-14) con sus implementaciones. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ModuloTiempoReal {

    @Binds
    abstract fun conexion(impl: ConexionKrossbow): ConexionStomp

    @Binds
    abstract fun canal(impl: TiempoRealStomp): CanalTiempoReal
}
