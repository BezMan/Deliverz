package com.example.deliverz.features.delivery.domain.model

import com.example.deliverz.core.pathfinding.GridPosition

object HospitalMap {
  const val GRID_SIZE = 100

  val blockedNodes: Set<GridPosition> = buildSet {
    // Vertical wall separating Pharmacy/Storage from rest of hospital
    for (y in 0..30) add(GridPosition(25, y))
    
    // Horizontal wall creating a central hub
    for (x in 30..70) add(GridPosition(x, 50))
    
    // Some pillars/structural blockades
    for (i in 0..5) {
      add(GridPosition(45 + i, 40))
      add(GridPosition(15 + i, 60))
    }
  }
}
