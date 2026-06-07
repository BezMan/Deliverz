# AI Coding Brief - Hospital Robot Delivery Dispatcher

Use this brief when generating the Android app implementation.

## Context
Build a high-performance hospital robot delivery dispatcher app. The goal is to demonstrate clean architecture, physics-based grid simulation, A* pathfinding, and intelligent mission dispatching.

## Stack
- Kotlin, Coroutines, Flow
- Jetpack Compose & Material3
- Hilt (Dependency Injection)
- Canvas API for performance rendering
- Single Android module
- Min SDK 26, target SDK 35

## Environment & Pathfinding
- **The Map**: A single-floor 2D grid of 100x100 tiles (X: 1-100, Y: 1-100).
- **Structural Obstacles**: `HospitalMap` defines a complex layout with narrow corridors and strategic gateways.
- **Algorithm**: `AStarPathfinder` implements the A* algorithm in pure Kotlin for decoupled testing.
- **Simulation**: Constant speed of 4 tiles/second (`250ms` delay per tile).

## Domain Types

```kotlin
data class GridPosition(val x: Int, val y: Int, val label: String? = null)

data class DeliveryTask(
    val id: String,
    val priority: Priority,
    val type: TaskType,
    val packageName: String,
    val origin: GridPosition,
    val destination: GridPosition,
    val status: TaskStatus,
    val path: List<GridPosition>, // Origin -> Destination
    val servicePath: List<GridPosition>, // Robot -> Origin
    val currentPathIndex: Int
)

enum class TaskType { DELIVERY, PICKUP, DROP_OFF }
enum class TaskStatus { QUEUED, DISPATCHED, IN_TRANSIT, DELIVERED, FAILED }
enum class Priority { HIGH, NORMAL }

data class RobotState(
    val currentPosition: GridPosition,
    val inventory: List<String>,
    val totalStepsTaken: Long,
    val maxCapacity: Int = 5
)
```

## Business Rules & Dispatching
- **Robot Singleton**: Persistent state that remembers position and total distance across the session.
- **Task Selection**:
    - `HIGH` priority tasks are always processed first in FIFO order.
    - `NORMAL` priority tasks are selected based on **shortest A* path** from the robot's current position to minimize dead travel.
- **Inventory Rules**:
    - `DELIVERY`: Pickup at origin, drop at destination.
    - `PICKUP`: Travel to origin, stay there awaiting tasks.
    - `DROP_OFF`: Start from current position, deliver to destination.
- **Batching**: If multiple `DROP_OFF` tasks target the same destination, the robot completes them sequentially without moving away.

## Repository Contract

```kotlin
interface DeliveryRepository {
    suspend fun createTask(
        priority: Priority,
        type: TaskType,
        packageName: String,
        origin: GridPosition,
        destination: GridPosition,
        estimatedArrivalSeconds: Long
    ): DeliveryResult<DeliveryTask>

    fun observeAllTasks(): Flow<List<DeliveryTask>>
    fun observeRobotState(): Flow<RobotState>
    suspend fun updatePriority(taskId: String, newPriority: Priority): DeliveryResult<Unit>
    suspend fun cancelTask(taskId: String): DeliveryResult<Unit>
}
```

## UI Requirements
- **Dashboard Map**: Persistent `Canvas` header showing the grid, walls, labeled locations, and the robot (Red Square).
- **Path Styles**: Dashed lines for service travel (empty); Solid Purple lines for cargo travel.
- **Form UI**: Bottom sheet that reacts to `TaskType`, pre-filling or locking fields (e.g. locking Origin for Drop-offs).
- **History Cards**: Condensed layout with `HH:mm:ss - HH:mm:ss` timestamps and no priority metadata.
- **Previews**: All UI components must include Jetpack Compose Previews with sample data.
