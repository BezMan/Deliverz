# AI Coding Brief

Use this brief when generating the Android app implementation.

## Context

Build a simplified Android hospital robot delivery dispatcher app for an
interview assignment. The goal is to demonstrate architecture, state
management, async/realtime handling, error handling, queue management, and
clear testing. Do not overbuild infrastructure.

## Stack

- Kotlin
- Jetpack Compose and Material3
- Hilt
- Kotlin Flow and Coroutines
- ViewModel, StateFlow, Channel for one-shot events
- JUnit 4 and kotlinx-coroutines-test
- Timber
- Single Android module
- Min SDK 26, target SDK 36

## Package Structure

```text
com.example.deliverz
  features/delivery/
    ui/       - screens, ViewModels, UiState, UiEvent, composables
    domain/   - delivery use cases, models, repository interface, result types
    data/     - FakeDeliveryRepository, fake queue processor, mock data
  core/
    di/       - Hilt modules, CoroutineModule, ApplicationScope
    domain/   - EstimateArrivalUseCase
    util/     - RobotConstants, extensions
```

## Hard Rules

1. Write domain, queue, retry, and ViewModel tests before implementation.
2. Do not put business logic in ViewModels or Composables.
3. Do not use LiveData.
4. Do not hardcode Dispatchers. Inject dispatchers with Hilt qualifiers.
5. Do not use GlobalScope.
6. Use an injected application-level `CoroutineScope` for the singleton
   repository queue processor.
7. Use `Channel<UiEvent>` for snackbars and confirmations.
8. Keep `FakeDeliveryRepository` as `@Singleton`.
9. Use `@Binds` for repository interface binding.
10. Do not add Room, Retrofit, or real network dependencies.
11. Prefer small focused files. Split files when they become hard to scan.
12. Put UI strings in `strings.xml`.
13. Add Compose previews for meaningful UI states.
14. Icons need content descriptions unless decorative.

## Domain Types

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
    QUEUED, DISPATCHED, IN_TRANSIT, STUCK, DELIVERED, FAILED
}

enum class Priority { HIGH, NORMAL }

sealed class DeliveryResult<out T> {
    data class Success<T>(val data: T) : DeliveryResult<T>()
    data class Error(val error: DomainError) : DeliveryResult<Nothing>()
}

sealed class DomainError {
    object TaskNotFound : DomainError()
    data class InvalidTask(val reason: String) : DomainError()
    data class InvalidPriorityChange(val reason: String) : DomainError()
    object RobotUnavailable : DomainError()
}
```

Same-origin-and-destination validation compares coordinates and floor only, not
the display label.

## Repository Contract

```kotlin
interface DeliveryRepository {
    suspend fun createTask(
        priority: Priority,
        origin: Location,
        destination: Location,
        estimatedArrivalSeconds: Long
    ): DeliveryResult<DeliveryTask>

    fun observeAllTasks(): Flow<List<DeliveryTask>>

    suspend fun updatePriority(
        taskId: String,
        newPriority: Priority
    ): DeliveryResult<Unit>

    suspend fun retryTask(taskId: String): DeliveryResult<DeliveryTask>

    fun getMockLocations(): List<Location>
}
```

The repository should not depend on use cases. Use cases depend on the
repository.

## Use Cases

- `EstimateArrivalUseCase` in `core/domain`
- `CreateDeliveryTaskUseCase`
- `UpdateTaskPriorityUseCase`
- `RetryDeliveryTaskUseCase`
- Optional: `GetMockLocationsUseCase`

`CreateDeliveryTaskUseCase` validates same coordinates/floor, calculates ETA
with `EstimateArrivalUseCase`, and passes `estimatedArrivalSeconds` into the
repository. Same coordinates/floor returns `DomainError.InvalidTask`.

`UpdateTaskPriorityUseCase` rules:

- `QUEUED`: allowed
- `DISPATCHED`: allowed
- `IN_TRANSIT`: rejected, "Robot already en route"
- `STUCK`: rejected, "Robot is re-routing"
- `DELIVERED`: rejected, "Task already completed"
- `FAILED`: rejected, "Task already completed"
- Unknown id: `TaskNotFound`

`RetryDeliveryTaskUseCase` rules:

- Only `FAILED` tasks can retry.
- Preserve the same task id.
- Preserve current priority.
- Move the task back to `QUEUED`.
- Increment `retryCount`.
- Clear `errorMessage`.

## Fake Repository Behavior

`FakeDeliveryRepository` owns one queue processor job. `createTask()` only adds
a `QUEUED` task. The processor starts the next queued task when there is no
active task.

Active statuses are `DISPATCHED`, `IN_TRANSIT`, and `STUCK`. Only one task may
be active at a time.

Selection order:

1. `HIGH` before `NORMAL`
2. oldest `createdAt` first

Lifecycle:

```text
QUEUED
  -> DISPATCHED
  -> IN_TRANSIT
  -> DELIVERED
```

Optional obstacle scenarios:

```text
IN_TRANSIT -> STUCK -> IN_TRANSIT -> DELIVERED
IN_TRANSIT -> STUCK -> FAILED
```

When a task becomes `DELIVERED` or `FAILED`, the robot is available and the next
queued task can start.

Inject deterministic scenario/random providers so tests and screenshots can
force normal, stuck-recovered, and stuck-failed flows.

## ETA Rules

ETA is normal travel time only. It does not include future stuck time.

- Start countdown when task becomes `IN_TRANSIT`.
- Pause countdown while task is `STUCK`.
- Resume from remaining time when task returns to `IN_TRANSIT`.
- Remove countdown when task becomes `DELIVERED` or `FAILED`.

## UI Requirements

Sections are ordered:

1. Active: `STUCK`, `IN_TRANSIT`, `DISPATCHED`
2. Queued: `QUEUED`
3. History: `FAILED`, `DELIVERED`

Within Active, show `STUCK` first to surface problems.

Task card:

- ID and status badge
- origin to destination labels with floors
- priority chip
- ETA countdown for `IN_TRANSIT`
- paused ETA marker for `STUCK`
- error message and Retry button for `FAILED`

Priority chip is enabled for `QUEUED` and `DISPATCHED`, disabled otherwise.

Create task:

- Use `ModalBottomSheet`, not a separate nav destination.
- Origin and destination dropdowns use mock locations.
- Submit disabled if selected origin/destination have the same coordinates and
  floor.
- Domain validation still enforces the same rule.
- Show live ETA preview.

## Revised Git Steps

Keep the TDD approach for domain, queue, and ViewModel logic. That is the
strongest interview signal. To get visible UI sooner, add a lightweight UI
checkpoint after the ViewModel instead of skipping tests.

1. `feat: project setup - package structure, Hilt, dispatchers`
2. `feat: domain layer - models, repository contract, result types`
3. `feat: EstimateArrivalUseCase with unit tests (TDD)`
4. `feat: create task use case with unit tests (TDD)`
5. `feat: update priority use case with unit tests (TDD)`
6. `feat: retry task use case with unit tests (TDD)`
7. `feat: fake repository queue processor with unit tests`
8. `feat: ViewModel state and events with unit tests`
9. `feat: minimal task list UI with real ViewModel data`
10. `feat: create task bottom sheet with ETA preview`
11. `feat: priority toggle and reactive sorting`
12. `feat: stuck state UI and paused ETA countdown`
13. `feat: failed state and retry action`
14. `docs: README, screenshots, screen recording`

Runnable checkpoints:

- After step 8: app logic can be exercised through tests.
- After step 9: real app UI is visible with live repository data.
- After step 10: end-to-end task creation is demonstrable.
