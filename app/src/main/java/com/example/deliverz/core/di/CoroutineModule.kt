package com.example.deliverz.core.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlin.annotation.AnnotationRetention.BINARY
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@Qualifier
@Retention(BINARY)
annotation class IoDispatcher

@Qualifier
@Retention(BINARY)
annotation class MainDispatcher

@Qualifier
@Retention(BINARY)
annotation class ApplicationScope

@Qualifier
@Retention(BINARY)
annotation class TestScope

@Module
@InstallIn(SingletonComponent::class)
object CoroutineModule {
  @Provides
  @IoDispatcher
  fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

  @Provides
  @MainDispatcher
  fun provideMainDispatcher(): CoroutineDispatcher = Dispatchers.Main

  @Provides
  @Singleton
  @ApplicationScope
  fun provideApplicationScope(@IoDispatcher dispatcher: CoroutineDispatcher): CoroutineScope =
    CoroutineScope(SupervisorJob() + dispatcher)

  @Provides
  @TestScope
  fun provideTestScope(): CoroutineScope? = null
}

