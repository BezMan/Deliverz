# Deliverz - Hospital Robot Dispatcher

Deliverz is a high-fidelity hospital robot delivery dispatcher app designed to demonstrate clean architecture, reactive state management, and algorithmic pathfinding on a 100x100 grid.

## Core Features

### 1. Visual Simulation & Grid-Based Pathfinding (A*)
The app features a real-time visual dashboard driven by a custom `Canvas` grid.
- **Structural Blueprint**: A complex hospital floor plan with narrow corridors and strategic doorways is defined in `HospitalMap`.
- **A* Algorithm**: High-performance shortest-path calculation that accounts for structural obstacles.
- **Dual-Path Visualization**: 
    - **Service Path (Dashed)**: Shows the robot moving "empty" to its next starting point.
    - **Delivery Path (Solid)**: Shows the robot carrying its cargo to the destination.
- **Smooth Animation**: Uses `animateOffsetAsState` to provide fluid, 60fps movement interpolation between discrete grid coordinates.

### 2. Intelligent Robot Dispatcher
A persistent `RobotState` tracks the robot's physical status, total distance traveled, and cargo.
- **Mission Batching**: The robot intelligently completes multiple "Drop-off" tasks at once if they target the same destination, minimizing idle travel.
- **Smart Selection**: For Normal priority tasks, the robot selects the next assignment based on **actual A* distance** from its current position to the task origin.
- **Inventory Management**: Tracks specific package categories (Medication, Food, etc.) with a strict **5-item cargo limit**.
- **Dynamic Task Types**:
    - **Delivery**: Pick up at A, Deliver to B.
    - **Pick up**: Travel to A and stay there to await further tasks.
    - **Drop off**: Deliver an item already in cargo to B.

### 3. Reactive Dashboard UI
- **Singleton Map Header**: A fixed, square grid visualization at the top of the screen provides a bird's-eye view of all operations.
- **Contextual Form**: The creation sheet reacts to the selected task type, locking or pre-filling coordinates (e.g., auto-setting the robot's current position as the start for drop-offs).
- **Condensed History**: Optimized history cards that maximize vertical data density by removing redundant metadata and combining start/end times into a single line.

## Technical Architecture

### UI Layer (Jetpack Compose)
- **Declarative Canvas**: Efficiently renders the 10,000-tile grid and movement paths without the overhead of the standard View system.
- **Unidirectional Data Flow**: UI state is strictly driven by StateFlows from the ViewModel, ensuring the simulation and labels are always synchronized.

### Domain Layer
- **Core Pathfinding**: Algorithmic logic is decoupled from Android dependencies in `core/pathfinding`, allowing for pure JUnit testing.
- **Task Lifecycle**: Robust management of `QUEUED` -> `DISPATCHED` -> `IN_TRANSIT` -> `DELIVERED` states.

### Data Layer
- **Physics-Based Simulation**: Uses coroutines and `delay` to simulate a constant movement speed of 4 tiles per second, updating both the robot's physical location and the task's progress telemetry.

## Setup & Testing
- **Minimum SDK**: 26
- **Target SDK**: 35
- **Dependency Injection**: Hilt
- **Testing**: Includes A* pathfinding validation, proximity-based selection tests, and ViewModel event handling.
