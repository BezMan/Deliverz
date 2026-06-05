# Hospital Robot Delivery - Android App

## Overview

A simplified Android dispatcher app for hospital robot delivery tasks.
An operator creates delivery tasks, observes realtime status changes as a
single robot executes them, and adjusts task priority while tasks are still
waiting or not yet moving.

The robot processes exactly one task at a time. New tasks enter a queue, and
the next task is selected by priority and creation time when the robot becomes
available.

## Assumptions

- Single robot operating in one hospital building.
- Operator is the only user; no authentication or multi-user scenarios.
- Robot speed is constant: `0.8 m/s` horizontally, plus a `30s` fixed penalty
  for each floor transition.
- Coordinates are X/Y on a per-floor grid from `0` to `100`; floors are
  integers starting at `1`.
- Backend is fully mocked. Status transitions are simulated with Kotlin Flow.
- Tasks are processed one at a time: `HIGH` priority before `NORMAL`, then by
  creation time.
- `DISPATCHED` means the robot is assigned but not yet moving. Priority may
  still change in this state.
- Once `IN_TRANSIT`, priority cannot change because the robot is committed.
- The robot may hit an obstacle mid-delivery, entering `STUCK`. This is a
  transient re-routing state that either resolves back to `IN_TRANSIT` or
  escalates to `FAILED`.
- ETA does not predict future stuck time. If the robot becomes stuck, the ETA
  countdown pauses and resumes after re-routing.
- Completed and failed tasks remain visible in a session history section. In
  production, history would be persisted and paginated.
- The mock simulation is app-process scoped. If the app process is killed, the
  in-memory queue is lost.

In production, robot status updates would be maintained through a foreground
service or WorkManager-backed task while the app is backgrounded, with FCM as a
fallback when the process is killed. For this assignment, the Flow simulation
stops when the process stops.

## Architecture

Single Android module, feature-first packages:

```text
com.example.deliverz
  features/
    delivery/
      ui/       - Compose screens, ViewModels, UiState, UiEvent
      domain/   - use cases, domain models, repository interface, result types
      data/     - repository implementation, fake queue processor, mock data
  core/
    di/         - Hilt modules, dispatchers, application scope
    domain/     - pure domain utilities such as EstimateArrivalUseCase
    util/       - constants, extensions, mappers
```

Key decisions:

- Repository interface is defined in the delivery domain layer; data implements
  it. ViewModels never touch data sources directly.
- Business logic lives in use cases, not in ViewModels or Composables.
- `EstimateArrivalUseCase` lives in `core/domain` because it is pure Kotlin
  math with no delivery-feature dependency.
- `UiState` is exposed as `StateFlow<DeliveryUiState>`.
- One-shot UI events use `Channel<UiEvent>` and `receiveAsFlow()` to avoid
  replaying snackbars on recomposition.
- Domain failures use `DeliveryResult<T>` and `DomainError`; UI does not catch
  raw exceptions.
- Coroutine dispatchers and an application-level coroutine scope are injected
  with Hilt.
- `FakeDeliveryRepository` is `@Singleton` so task state survives ViewModel
  recreation. It uses an injected application scope, not `viewModelScope`.

## Data Model

```kotlin
data class DeliveryTask(
    val id: String,
    val createdAt: Long,
    val priority: Priority,
    val origin: Location,
    val destination: Location,
    val status: TaskStatus,
    val assignedRobotId: String?,
    val estimatedArrivalSeconds: Long?,
    val retryCount: Int = 0,
    val errorMessage: String?
)

data class Location(
    val label: String,
    val x: Double,
    val y: Double,
    val floor: Int?
)

enum class TaskStatus {
    QUEUED,
    DISPATCHED,
    IN_TRANSIT,
    STUCK,
    DELIVERED,
    FAILED
}

enum class Priority { HIGH, NORMAL }
```

Two locations are considered the same for validation when their coordinates and
floor match. The display label is not part of equality for this business rule.

## Queue Management

`createTask()` only creates a `QUEUED` task and adds it to the repository state.
`CreateDeliveryTaskUseCase` calculates the normal ETA before delegating to the
repository, so queued tasks already carry their expected travel time. The
repository owns a single queue processor job. The processor:

1. Waits until no task is active.
2. Selects the next queued task by `HIGH` before `NORMAL`, then oldest first.
3. Moves the task through `DISPATCHED`, `IN_TRANSIT`, and then either
   `DELIVERED` or `FAILED`.
4. Immediately frees the robot after `DELIVERED` or `FAILED`, then starts the
   next queued task.

Active statuses are `DISPATCHED`, `IN_TRANSIT`, and `STUCK`. Only one task may
have one of those statuses at a time.

## Retry Behavior

Retry does not create a new task. It keeps the same task id and moves the failed
task back to the queue:

- Preserve `id`, `origin`, `destination`, and current `priority`.
- Set status back to `QUEUED`.
- Increment `retryCount`.
- Clear `errorMessage`.
- Re-enter normal queue ordering.

This gives the operator an audit trail without introducing duplicate task ids.

## ETA Algorithm

`EstimateArrivalUseCase` calculates the normal travel time between two
locations using Euclidean distance plus a fixed floor-transition penalty:

```kotlin
fun execute(from: Location, to: Location): Duration {
    val horizontal = sqrt(
        (from.x - to.x).pow(2) + (from.y - to.y).pow(2)
    )
    val floorPenalty =
        abs((from.floor ?: 0) - (to.floor ?: 0)) *
            RobotConstants.FLOOR_TRANSITION_SECONDS
    val seconds = horizontal / RobotConstants.SPEED_MPS + floorPenalty
    return seconds.seconds
}
```

ETA represents expected travel time only. It does not include future obstacle or
stuck time. When `STUCK` occurs, the countdown pauses. When the task returns to
`IN_TRANSIT`, the countdown resumes from the remaining time.

Path planning and collision avoidance are assumed to be handled by the robot's
onboard system. The app reflects status updates from the fleet manager.

## Async And Realtime Handling

In production, robot status updates would arrive through WebSocket or SSE. For
this mock, the repository simulates status updates with coroutines and Flow.

The fake repository uses deterministic test hooks for status scenarios:

- normal delivery
- stuck then recovered
- stuck then failed

This keeps screenshots and tests reliable while still allowing randomized
behavior in manual demos.

## Error Handling

- `DeliveryResult<T>` has `Success<T>` and `Error(DomainError)`.
- `DomainError` includes `TaskNotFound`, `InvalidTask`,
  `InvalidPriorityChange`, and `RobotUnavailable`.
- Same-origin-and-destination validation returns `InvalidTask`; the submit
  button is also disabled for better UX.
- Business rule violations emit typed domain errors, never thrown exceptions.
- Repository flow errors are caught at the repository boundary and converted to
  failed task state where appropriate.
- `STUCK` is not a terminal error. It appears as an amber re-routing state with
  paused ETA.
- `FAILED` tasks show the error message and a Retry button.

## UI And UX

The task list is split into three sections:

1. `Active`: `STUCK`, `IN_TRANSIT`, `DISPATCHED`
2. `Queued`: `QUEUED`, sorted by priority and creation time
3. `History`: `FAILED`, `DELIVERED`

History cards are visually muted and read-only, except failed tasks keep a
Retry button. Delivered tasks can be dimmed more aggressively than failed tasks.

Create task uses a `ModalBottomSheet` anchored to the task list. The sheet is
not a separate navigation destination.

## What I Would Improve In Production

- Replace the Flow mock with OkHttp WebSocket wrapped in `callbackFlow`.
- Persist tasks with Room so queue and history survive app restarts.
- Move queue scheduling to the backend; the app reflects server state.
- Foreground service or WorkManager for background monitoring, plus FCM fallback.
- Real coordinate map with floor-plan image and tap-to-select locations.
- Multi-floor map switcher with elevator nodes.
- Robot live-position overlay.
- Authentication and operator audit trail.
- Paginated task history.
- DTOs separate from domain models with mapper functions.
- Broader UI, integration, and screenshot tests.

## Simplifications

- No real backend.
- Single robot only.
- In-memory queue.
- Fixed mock locations selected through dropdowns.
- No authentication.
- No Room, Retrofit, or real network layer.
