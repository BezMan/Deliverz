package com.example.deliverz.features.delivery.data

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ScenarioModule {
  @Provides
  @Singleton
  fun provideDeliveryScenarioProvider(): DeliveryScenarioProvider = RandomDeliveryScenarioProvider()
}

