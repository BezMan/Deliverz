package com.example.deliverz.core.util

object RobotConstants {
    const val ROBOT_ID = "robot-1"
    const val STEP_DELAY_MS = 250L // Controls the physical speed of the robot as it moves from one grid tile to another. It's used for UI animations and ETA calculations.
    const val IDLE_DELAY_MS = 5000L // Controls how often the robot's "brain" (the queue processor) checks for new tasks when it's idle or waiting
    const val UNLOAD_DELAY_MS = 5000L
    const val MAX_CARGO_CAPACITY = 5
}
