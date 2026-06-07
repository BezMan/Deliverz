# Deliverz - Hospital Robot Dispatcher

Deliverz is a simplified hospital robot delivery dispatcher app designed to demonstrate clean architecture, reactive state management, and algorithmic pathfinding on a 2D grid.

## Core Features

### 1. Grid-Based Pathfinding (A*)
The robot operates on a **100x100 grid** representing a hospital floor.
- **Structural Blueprint**: A static set of blocked nodes (walls, restricted zones) is defined in the `HospitalMap`.
- **Optimal Routing**: Shortest paths are pre-calculated using the **A* algorithm**, ensuring the robot bypasses structural obstacles efficiently.
- **Real-Time Progress**: During transit, the UI updates at 4 tiles/second, displaying the robot's specific `(x, y)` vector and a progress bar.

### 2. Robot Singleton & Inventory Management
A persistent `RobotState` tracks the robot's physical status throughout the app's lifecycle:
- **Location**: The robot remembers its last destination and starts new tasks from its current position.
- **Inventory**: Tracks packages onboard with a **5-item capacity limit**.
- **Task Types**: 
    - **Pickup**: Travels to a location to collect a new package.
    - **Drop-off**: Travels to a destination to deliver a package from inventory.
- **Intelligent Reservations**: The dispatcher prevents "double-tasking" by filtering available packages based on both current inventory and already queued tasks.

### 3. Queue & Dispatch Management
- **FIFO Processing**: Tasks are handled in order of priority (High > Normal) and then creation time.
- **Reactive Updates**: The simulation reacts immediately to task creation or cancellation, dispatching the next available task without idle time.
- **Full Lifecycle**: Tasks transition through `QUEUED` -> `DISPATCHED` -> `IN_TRANSIT` -> `DELIVERED`.

## Technical Architecture

### UI Layer (Jetpack Compose)
- **Modal Bottom Sheet**: A single-height sheet for task creation with dynamic inputs (TextField for pickups, Dropdown for drop-offs).
- **Reactive Task Cards**: Components use `derivedStateOf` to bind efficiently to real-time coordinate and progress data.
- **Dispatcher Dashboard**: Grouped sections for Active, Queued, and History tasks with contextual actions (Priority Toggle, Cancel, Retry).

### Domain Layer
- **Use Cases**: Encapsulated logic for `FindShortestPath`, `EstimateArrival`, and task lifecycle operations.
- **Unified Model**: `GridPosition` serves as the single source of truth for coordinates and labels, with custom equality to support coordinate-based pathfinding.

### Data Layer
- **FakeRepository**: An in-memory singleton managing hot flows of task data and robot state.
- **Hot Simulation**: Coroutine-based movement loops that simulate physics and timing on a background dispatcher.

## Setup & Testing
- **Minimum SDK**: 26
- **Target SDK**: 36
- **Dependency Injection**: Hilt
- **Testing**: Includes A* algorithmic tests and ViewModel state validation using `runTest` and `backgroundScope` to handle infinite simulation loops.
