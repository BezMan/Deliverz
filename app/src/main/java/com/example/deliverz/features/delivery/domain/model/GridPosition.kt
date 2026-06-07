package com.example.deliverz.features.delivery.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class GridPosition(
  val x: Int,
  val y: Int,
  val label: String? = null,
) {
  // Equality and HashCode are based only on coordinates.
  // This allows GridPositions to be used in Sets/Maps for pathfinding
  // even if one has a label (like "Pharmacy") and another doesn't.
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is GridPosition) return false
    return x == other.x && y == other.y
  }

  override fun hashCode(): Int {
    var result = x
    result = 31 * result + y
    return result
  }
}

fun GridPosition.hasSameCoordinatesAs(other: GridPosition): Boolean =
  this.x == other.x && this.y == other.y
