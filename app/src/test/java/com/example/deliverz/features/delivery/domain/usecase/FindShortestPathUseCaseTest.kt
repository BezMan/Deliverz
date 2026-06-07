package com.example.deliverz.features.delivery.domain.usecase

import com.example.deliverz.features.delivery.domain.model.GridPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FindShortestPathUseCaseTest {
    private val useCase = FindShortestPathUseCase()

    @Test
    fun `direct path when no obstacles`() {
        val origin = GridPosition(1, 1)
        val destination = GridPosition(1, 3)
        val path = useCase.execute(origin, destination)
        
        assertNotNull(path)
        assertEquals(3, path!!.size)
        assertEquals(origin, path.first())
        assertEquals(destination, path.last())
        assertEquals(GridPosition(1, 2), path[1])
    }

    @Test
    fun `path avoids obstacles`() {
        val origin = GridPosition(1, 1)
        val destination = GridPosition(3, 1)
        // Obstacle at (2, 1) forces robot to go (1,1) -> (1,2) -> (2,2) -> (3,2) -> (3,1) or similar
        val obstacles = setOf(GridPosition(2, 1))
        
        val path = useCase.execute(origin, destination, obstacles)
        
        assertNotNull(path)
        assertTrue(path!!.none { it in obstacles })
        assertEquals(origin, path.first())
        assertEquals(destination, path.last())
    }

    @Test
    fun `returns null when no path exists`() {
        val origin = GridPosition(1, 1)
        val destination = GridPosition(3, 1)
        // Cage around destination
        val obstacles = setOf(
            GridPosition(3, 0), GridPosition(3, 2), GridPosition(2, 1), GridPosition(4, 1)
        )
        
        val path = useCase.execute(origin, destination, obstacles)
        
        assertNull(path)
    }

    @Test
    fun `handles same origin and destination`() {
        val pos = GridPosition(5, 5)
        val path = useCase.execute(pos, pos)
        
        assertNotNull(path)
        assertEquals(1, path!!.size)
        assertEquals(pos, path.first())
    }
}
