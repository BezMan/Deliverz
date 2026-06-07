package com.example.deliverz.core.pathfinding

object HospitalMap {
  const val GRID_SIZE = 100

  val blockedNodes: Set<GridPosition> = buildSet {
    // 1. Left Vertical Wing Separator
    for (y in 0..100) {
        if (y !in 40..46) add(GridPosition(25, y))
    }
    
    // 2. Right Vertical Wing Separator
    for (y in 0..100) {
        if (y !in 54..60) add(GridPosition(70, y))
    }
    
    // 3. Central Hub Horizontal Walls
    for (x in 25..70) {
        if (x !in 45..55) {
            add(GridPosition(x, 30))
            add(GridPosition(x, 70))
        }
    }

    // 4. Interior barriers for narrow corridors
    for (x in 0..15) add(GridPosition(x, 55))
    for (x in 80..100) add(GridPosition(x, 45))
    
    for (y in 70..90) add(GridPosition(45, y))
    for (y in 10..30) add(GridPosition(55, y))
  }
}
