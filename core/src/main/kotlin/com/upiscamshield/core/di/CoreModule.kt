package com.upiscamshield.core.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

/**
 * Qualifier annotation for the application-level CoroutineScope.
 * This scope lives for the entire application lifetime.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

/**
 * CoreModule
 *
 * Provides application-wide singletons for:
 *  - Application-level CoroutineScope (SupervisorJob + Main dispatcher)
 *  - Dispatchers (IO, Default) for injection where needed
 */
@Module
@InstallIn(SingletonComponent::class)
object CoreModule {

    /**
     * Application-scoped CoroutineScope with a SupervisorJob.
     * Child coroutines that fail don't cancel siblings.
     * Lives until the Application process is killed.
     */
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}
