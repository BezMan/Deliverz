package com.example.deliverz.features.delivery.data

enum class DeliveryScenario {
  NORMAL,
  STUCK_RECOVERED,
  STUCK_FAILED,
}

interface DeliveryScenarioProvider {
  fun nextScenario(): DeliveryScenario
}

class RandomDeliveryScenarioProvider : DeliveryScenarioProvider {
  override fun nextScenario(): DeliveryScenario {
    if (kotlin.random.Random.nextFloat() >= STUCK_PROBABILITY) return DeliveryScenario.NORMAL
    return if (kotlin.random.Random.nextFloat() < STUCK_FAILURE_PROBABILITY) {
      DeliveryScenario.STUCK_FAILED
    } else {
      DeliveryScenario.STUCK_RECOVERED
    }
  }

  private companion object {
    const val STUCK_PROBABILITY = 0.30f
    const val STUCK_FAILURE_PROBABILITY = 0.40f
  }
}

