# AI Coding Brief - Hospital Robot Delivery Dispatcher

Use this brief when generating the Android app implementation.

## Context
Build a simplified Android hospital robot delivery dispatcher app for an interview assignment. The goal is to demonstrate architecture, state management, algorithmic pathfinding (A*), and inventory management.

## Stack
- Kotlin, Coroutines, Flow
- Jetpack Compose & Material3
- Hilt (Dependency Injection)
- ViewModel, StateFlow, Channel
- Single Android module
- Min SDK 26, target SDK 36

## Environment & Pathfinding
- **The Map**: A single-floor 2D grid of 100x100 tiles (X: 1-100, Y: 1-100).
- **Structural Obstacles**: `HospitalMap` defines a static set of `GridPosition` blocked nodes (walls, pillars).
- **Algorithm**: `FindShortestPathUseCase` implements A* to calculate tile-by-tile paths avoiding blocked nodes.
- **Simulation**: Robot moves at 4 tiles/second (`250ms` delay per tile).

## Domain Types

```kotlin
data class GridPosition(
    val x: Int,
    val y: Int,
    val label: String? = null
) // Equality/HashCode based only on x,y

data class DeliveryTask(
    val id: String,
    val createdAt: Long,
    val completedAt: Long? = null,
    val priority: Priority,
    val type: TaskType,
    val packageName: String,
    val origin: GridPosition,
    val destination: GridPosition,
    val status: TaskStatus,
    val path: List<GridPosition>,
    val currentPathIndex: Int,
    val errorMessage: String? = null
)

enum class TaskStatus { QUEUED, DISPATCHED, IN_TRANSIT, DELIVERED, FAILED }
enum class TaskType { PICKUP, DROP_OFF }
enum class Priority { HIGH, NORMAL }

data class RobotState(
    val currentPosition: GridPosition,
    val inventory: List<String>,
    val maxCapacity: Int = 5
)
```

## Robot State & Inventory Rules
- **Robot Singleton**: `FakeDeliveryRepository` manages a single `RobotState` that persists across the app lifecycle.
- **Task Types**:
    - `PICKUP`: Robot travels to origin, "picks up" `packageName`, adds to `inventory`.
    - `DROP_OFF`: Robot travels to destination, "drops off" `packageName`, removes from `inventory`.
- **Reservation Logic**:
    - A package cannot be picked up if a `QUEUED/ACTIVE` task already targets it.
    - A package can only be dropped off if it is in the robot's `inventory` and not already targeted by a `QUEUED/ACTIVE` drop-off task.
- **Path Continuity**: When a task starts, the robot calculates the path from its **current physical position** to the task's destination (via the origin for pickups).

## Repository Contract

```kotlin
interface DeliveryRepository {
    suspend fun createTask(
        priority: Priority,
        type: TaskType,
        packageName: String,
        origin: GridPosition,
        destination: GridPosition
    ): DeliveryResult<DeliveryTask>

    fun observeAllTasks(): Flow<List<DeliveryTask>>
    fun observeRobotState(): Flow<RobotState>
    
    suspend fun updatePriority(taskId: String, newPriority: Priority): DeliveryResult<Unit>
    suspend fun cancelTask(taskId: String): DeliveryResult<Unit>
    suspend fun retryTask(taskId: String): DeliveryResult<DeliveryTask>
    fun getMockLocations(): List<GridPosition>
}
```

## UI Requirements
- **Task List**: 
    - Active: `IN_TRANSIT`, `DISPATCHED`
    - Queued: `QUEUED` (Sorted by Priority then CreatedAt)
    - History: `DELIVERED`, `FAILED` (Sorted by `completedAt` Descending)
- **Active Card**: Shows ID, status, path (Origin -> Destination), real-time vector `(x, y)`, steps remaining, and a `LinearProgressIndicator`.
- **History Card**: Shows ID, status, package name, and "Started/Finished" timestamps.
- **Create Task Bottom Sheet**:
    - Single anchored height (`skipPartiallyExpanded = true`).
    - Toggle for `PICKUP` vs `DROP_OFF`.
    - `PICKUP`: User types `packageName` via TextField.
    - `DROP_OFF`: User selects from filtered `inventory` via Dropdown.
    - Live ETA preview based on A* path length.
- **Cancel Flow**: Confirmation dialog ("Are you sure?") before removing any non-completed task.
