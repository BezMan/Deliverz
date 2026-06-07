package com.example.deliverz.features.delivery.domain.usecase

import com.example.deliverz.features.delivery.domain.model.GridPosition
import com.example.deliverz.features.delivery.domain.model.HospitalMap
import java.util.PriorityQueue
import javax.inject.Inject
import kotlin.math.abs

class FindShortestPathUseCase @Inject constructor() {

    /**
     * Finds the shortest path avoiding blocked nodes using A*.
     * Returns null if no path exists.
     */
    fun execute(
        origin: GridPosition,
        destination: GridPosition,
        temporaryObstacles: Set<GridPosition> = emptySet(),
    ): List<GridPosition>? {
        if (origin == destination) return listOf(origin)

        val blockedNodes = HospitalMap.blockedNodes + temporaryObstacles
        val gridSize = HospitalMap.GRID_SIZE

        val openSet = PriorityQueue<Node>(compareBy { it.fScore })
        val closedSet = mutableSetOf<GridPosition>()
        val nodes = mutableMapOf<GridPosition, Node>()

        val startNode = Node(origin, gScore = 0, hScore = heuristic(origin, destination))
        openSet.add(startNode)
        nodes[origin] = startNode

        while (openSet.isNotEmpty()) {
            val current = openSet.poll() ?: break
            if (current.pos == destination) return reconstructPath(current)

            closedSet.add(current.pos)

            for (neighborPos in getNeighbors(current.pos, gridSize)) {
                if (neighborPos in blockedNodes || neighborPos in closedSet) continue

                val tentativeGScore = current.gScore + 1
                val neighborNode = nodes.getOrPut(neighborPos) { 
                    Node(neighborPos, hScore = heuristic(neighborPos, destination)) 
                }

                if (tentativeGScore < neighborNode.gScore) {
                    neighborNode.parent = current
                    neighborNode.gScore = tentativeGScore
                    if (!openSet.contains(neighborNode)) {
                        openSet.add(neighborNode)
                    }
                }
            }
        }
        return null // No path found
    }

    private fun heuristic(a: GridPosition, b: GridPosition): Int = 
        abs(a.x - b.x) + abs(a.y - b.y)

    private fun getNeighbors(pos: GridPosition, size: Int): List<GridPosition> {
        return listOf(
            GridPosition(pos.x + 1, pos.y), GridPosition(pos.x - 1, pos.y),
            GridPosition(pos.x, pos.y + 1), GridPosition(pos.x, pos.y - 1)
        ).filter { it.x in 1..size && it.y in 1..size }
    }

    private fun reconstructPath(node: Node): List<GridPosition> {
        val path = mutableListOf<GridPosition>()
        var curr: Node? = node
        while (curr != null) {
            path.add(curr.pos)
            curr = curr.parent
        }
        return path.reversed()
    }

    private class Node(
        val pos: GridPosition,
        var parent: Node? = null,
        var gScore: Int = Int.MAX_VALUE,
        val hScore: Int = 0
    ) {
        val fScore: Int get() = gScore + hScore
    }
}
