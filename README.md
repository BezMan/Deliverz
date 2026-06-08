# Deliverz - Autonomous Hospital Robot Dispatcher

Deliverz is a high-fidelity logistics simulation demonstrating modern Android development practices. It features a physics-based grid environment where an autonomous robot performs multi-category package deliveries using real-time A* pathfinding.

https://github.com/user-attachments/assets/7e6adad8-4fed-437b-905d-206554f50acc



---

## 1. Business Objectives & Considerations
In a busy hospital, logistics efficiency directly impacts patient care. This app simulates a dispatcher that optimizes robot movement to reduce "dead travel" (moving without cargo).
*   **Operational Efficiency**: The system prioritizes tasks not just by time, but by physical proximity using A* distance, ensuring the robot picks the most "sensible" next job.
*   **Resource Constraints**: Strictly enforces a 5-item cargo limit, simulating physical payload capacity.
*   **Mission Criticality**: Supports different priority levels, ensuring high-priority medical supplies bypass the standard proximity-based queue.

## 2. Technical Architecture
The project follows **Clean Architecture** principles with a clear separation of concerns.

### Code Organization
*   **`core.pathfinding`**: A pure Kotlin module containing the A* algorithm and structural map data. Decoupled from Android for 100% testability.
*   **`features.delivery.domain`**: Business rules, task lifecycle states, and repository interfaces.
*   **`features.delivery.data`**: The `SimulatedDeliveryRepository` which acts as the "heart" of the app, running the real-time movement loops.
*   **`features.delivery.ui`**: Stateless Compose components driven by a reactive ViewModel.

### Data Flow & State Management
*   **Unidirectional Data Flow (UDF)**: The repository maintains a `MutableStateFlow` of the `RobotState`. Any movement update triggers a cascade that flows through the ViewModel to the UI.
*   **Real-time Simulation**: Uses Coroutines with `delay` to simulate a constant speed of 4 tiles/second. The system employs an **autonomous polling loop** that monitors the task queue every `IDLE_DELAY_MS`, simulating a real-world controller's discovery cycle.
*   **Reactive Monitoring**: The repository continuously monitors and broadcasts various states including robot telemetry (position, cargo), task progress (steps remaining, ETA), and operational status (Dispatched vs. In-Transit).

## 3. Design & Algos

### A* Pathfinding
The robot uses the **A* Search Algorithm** with a Manhattan distance heuristic to find the absolute shortest path around structural walls.
*   **Proximity Dispatching**: When selecting the next `A* optimized` task, the dispatcher runs A* calculations against all queued jobs to find the one with the fewest walking steps from the robot's current position.

### High-Performance Rendering
*   **Compose Canvas**: Instead of standard Views, the 100x100 grid (10,000 potential nodes) is rendered via the Canvas API. This allows for fluid, 60fps animations of the robot square and paths with negligible CPU overhead.
*   **Coordinate Interpolation**: Uses `animateOffsetAsState` to provide smooth visual transitions between discrete integer grid coordinates.

## 4. Operational Handling

### Async & Real-time Handling
*   **Concurrency**: The repository uses a dedicated `applicationScope` to ensure the robot continues moving even if the user navigates away or rotates the screen.
*   **Event Bus**: A `Channel` is used for one-time UI events like "Task Created" or "Cargo Full" alerts, preventing event loss during configuration changes.

### Error Handling
*   **Validation**: Tasks are validated at the Domain layer (e.g., preventing multi-stop deliveries to the same spot).
*   **Physical Feedback**: Standard Android Toasts are used for system alerts to ensure they remain visible over the top of the creation sheet.

---

## 5. Implementation Assumptions & Simplifications
*   **2D Grid**: The hospital is currently simulated as a flat 2D plane; vertical travel (elevators) is not modeled.
*   **Deterministic Simulation**: The robot always follows the pre-calculated shortest path; it does not encounter dynamic obstacles (people) in this version.
*   **Single Robot**: The dispatcher currently manages a single autonomous agent.

## 6. Future Production Improvements
*   **Advanced Error Recovery**: Implementing "blocked path" detection where the robot must dynamically re-route or retry a mission.
*   **Battery & Maintenance**: "Return to Dock" features triggered by low battery levels or reaching total step thresholds.
*   **Persistence**: Data persistence using a Room database to survive app process death and maintain historical records.
*   **Z-Axis Support**: Modeling multiple floors with associated time penalties for elevator wait times.
*   **Enhanced UI/UX**: 
    *   Dedicated screens for full-screen Map, Task History, and active/queued task management.
    *   System-wide alerts and push notifications for delivery completion.
*   **Multi-Agent Coordination**: Support for multiple robots with collision avoidance logic.

---

## Setup & Testing
*   **Unit Tests**: Located in `app/src/test`. Focuses on A* logic, mission selection, and repository state transitions.
*   **Mock Repositories**: The project uses `SimulatedDeliveryRepository` for the app and a lightweight `TestDeliveryRepository` for unit tests to ensure fast, deterministic execution.
