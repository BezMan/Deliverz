package com.example.deliverz.core.pathfinding

import java.util.PriorityQueue
import javax.inject.Inject

class AStarPathfinder @Inject constructor() {
    fun findPath(
        start: GridPosition,
        goal: GridPosition,
        blocked: Set<GridPosition> = HospitalMap.blockedNodes,
        gridSize: Int = HospitalMap.GRID_SIZE
    ): List<GridPosition>? {
        if (start == goal) return listOf(start)
        
        val openSet = PriorityQueue<Node>(compareBy { it.fScore })
        val closedSet = mutableSetOf<GridPosition>()
        val nodes = mutableMapOf<GridPosition, Node>()

        fun getNode(pos: GridPosition): Node = nodes.getOrPut(pos) { Node(pos) }

        val startNode = getNode(start)
        startNode.gScore = 0
        startNode.fScore = heuristic(start, goal)
        openSet.add(startNode)

        while (openSet.isNotEmpty()) {
            val current = openSet.poll() ?: break
            if (current.pos == goal) return reconstructPath(current)

            closedSet.add(current.pos)

            for (neighborPos in getNeighbors(current.pos, gridSize)) {
                if (neighborPos in blocked || neighborPos in closedSet) continue

                val tentativeGScore = current.gScore + 1
                val neighbor = getNode(neighborPos)

                if (tentativeGScore < neighbor.gScore) {
                    neighbor.parent = current
                    neighbor.gScore = tentativeGScore
                    neighbor.fScore = tentativeGScore + heuristic(neighborPos, goal)
                    if (!openSet.contains(neighbor)) {
                        openSet.add(neighbor)
                    }
                }
            }
        }
        return null
    }

    private fun heuristic(a: GridPosition, b: GridPosition): Int =
        kotlin.math.abs(a.x - b.x) + kotlin.math.abs(a.y - b.y)

    private fun getNeighbors(pos: GridPosition, size: Int): List<GridPosition> {
        return listOf(
            GridPosition(pos.x + 1, pos.y),
            GridPosition(pos.x - 1, pos.y),
            GridPosition(pos.x, pos.y + 1),
            GridPosition(pos.x, pos.y - 1)
        ).filter { it.x in 0..size && it.y in 0..size }
    }

    private fun reconstructPath(node: Node): List<GridPosition> {
        val path = mutableListOf<GridPosition>()
        var current: Node? = node
        while (current != null) {
            path.add(current.pos)
            current = current.parent
        }
        return path.reversed()
    }

    private class Node(val pos: GridPosition) {
        var parent: Node? = null
        var gScore: Int = Int.MAX_VALUE
        var fScore: Int = Int.MAX_VALUE
    }
}
