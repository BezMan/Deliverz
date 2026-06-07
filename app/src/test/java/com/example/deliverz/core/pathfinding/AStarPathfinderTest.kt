package com.example.deliverz.core.pathfinding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AStarPathfinderTest {
  private val pathfinder = AStarPathfinder()

  @Test
  fun unobstructedPath_returnsDirectRoute() {
    val start = GridPosition(1, 1)
    val goal = GridPosition(1, 5)
    
    val path = pathfinder.findPath(start, goal, blocked = emptySet())
    
    assertNotNull(path)
    assertEquals(5, path!!.size)
    assertEquals(start, path.first())
    assertEquals(goal, path.last())
  }

  @Test
  fun pathWithWall_navigatesAroundObstacle() {
    val start = GridPosition(1, 1)
    val goal = GridPosition(3, 1)
    // Wall at (2,1)
    val blocked = setOf(GridPosition(2, 1))
    
    val path = pathfinder.findPath(start, goal, blocked = blocked)
    
    assertNotNull(path)
    // Path should go (1,1) -> (1,2) or (1,0) -> (2,2) or (2,0) -> (3,2) or (3,0) -> (3,1)
    // Basic check is that it doesn't contain the wall
    assertTrue(path!!.none { it == GridPosition(2, 1) })
  }

  @Test
  fun trappedGoal_returnsNull() {
    val start = GridPosition(1, 1)
    val goal = GridPosition(5, 5)
    // Box wall around goal
    val blocked = setOf(
        GridPosition(4, 5), GridPosition(6, 5),
        GridPosition(5, 4), GridPosition(5, 6)
    )
    
    val path = pathfinder.findPath(start, goal, blocked = blocked)
    
    assertNull(path)
  }

  @Test
  fun hospitalMap_pharmacyToICU_isReachable() {
      val pharmacy = GridPosition(10, 15)
      val icu = GridPosition(45, 50)
      
      val path = pathfinder.findPath(pharmacy, icu)
      
      assertNotNull("Pharmacy should be able to reach ICU in the current map", path)
  }
}
