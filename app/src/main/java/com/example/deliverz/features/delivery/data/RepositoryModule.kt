package com.example.deliverz.features.delivery.data

import com.example.deliverz.features.delivery.domain.DeliveryRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface RepositoryModule {
  @Binds
  @Singleton
  fun bindDeliveryRepository(repository: SimulatedDeliveryRepository): DeliveryRepository
}

