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
- **Polling Loop**: Autonomous mission dispatcher polls the queue every `250ms` (`IDLE_DELAY_MS`) when idle or waiting.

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
enum class Priority { HIGH, NORMAL } // NORMAL is displayed as "A* optimized"

data class RobotState(
    val currentPosition: GridPosition,
    val inventory: List<String>,
    val totalStepsTaken: Long,
    val maxCapacity: Int = 5 // RobotConstants.MAX_CARGO_CAPACITY
)
```

## Architecture: Use Case Pattern
The project enforces strict separation of concerns using Use Cases. The `ViewModel` must not access the `Repository` directly for domain operations.

- `CreateDeliveryTaskUseCase`: Validates and initiates new missions.
- `UpdateTaskPriorityUseCase`: Handles priority toggling with state validation.
- `CancelTaskUseCase`: Manages task removal.
- `ObserveTasksUseCase` & `ObserveRobotStateUseCase`: Provide reactive data streams.

## Business Rules & Dispatching
- **Simulated Repository**: `SimulatedDeliveryRepository` acts as the production engine, managing real-time physics and the mission queue.
- **Task Selection**:
    - `HIGH` priority tasks are always processed first in FIFO order.
    - `NORMAL` (`A* optimized`) priority tasks are selected based on the **actual walking distance** (via A*) from the robot's current finishing position.
- **Operational Flow**:
    - `PICKUP`: Robot travels to origin and stays there to await tasks.
    - `DROP_OFF`: Robot delivers cargo from its current position to the destination.
    - `BATCHING`: If multiple Drop-offs target the same destination, the robot completes them sequentially without moving away.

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
- **Dashboard Map**: Persistent `Canvas` header with a **thin purple border** (`BrandPurple`) showing the grid, walls, and robot (Red Circle with White Border).
- **Path Styles**: Thick Dashed lines for service travel; Solid Purple lines (`BrandPurple`) for cargo travel.
- **Form UI**: Bottom sheet that reacts to `TaskType`, filtering the Package Category dropdown (e.g., showing only current cargo for Drop-offs). Includes ETA preview via `TimeUtils`.
- **History Cards**: Compact layout with `HH:mm:ss - HH:mm:ss` timestamps (via `TimeUtils.formatTime`), labeled as "Completed", and no priority metadata.

## Future Roadmap
- **Dynamic Re-routing**: Detected blocked paths and re-calculate/retry.
- **Return to Dock**: Triggered by low battery or total step thresholds.
- **Persistence**: Room DB for task history and state recovery.
- **Z-Axis**: Multi-floor support with elevator time penalties.
- **Notifications**: System alerts for delivery milestones.
