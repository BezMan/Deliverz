package com.example.deliverz.features.delivery.domain.model

data class Location(
  val label: String,
  val x: Double,
  val y: Double,
  val floor: Int?,
)

fun Location.hasSameCoordinatesAs(other: Location): Boolean =
  x == other.x && y == other.y && floor == other.floor

