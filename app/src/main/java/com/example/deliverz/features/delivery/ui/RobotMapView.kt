package com.example.deliverz.features.delivery.ui

import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.deliverz.core.pathfinding.HospitalMap
import com.example.deliverz.core.util.RobotConstants
import com.example.deliverz.features.delivery.domain.model.DeliveryTask
import com.example.deliverz.core.pathfinding.GridPosition
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskStatus
import com.example.deliverz.features.delivery.domain.model.TaskType
import com.example.deliverz.theme.BrandPurple
import com.example.deliverz.theme.DeliverzTheme
import androidx.compose.ui.tooling.preview.Preview

@Composable
fun RobotMapView(
  robotPosition: GridPosition,
  activeTask: DeliveryTask?,
  locations: List<GridPosition>,
  modifier: Modifier = Modifier
) {
  val gridSize = HospitalMap.GRID_SIZE
  val blockedNodes = HospitalMap.blockedNodes

  val animatedRobotOffset by animateOffsetAsState(
    targetValue = Offset(robotPosition.x.toFloat(), robotPosition.y.toFloat()),
    animationSpec = tween(durationMillis = RobotConstants.STEP_DELAY_MS.toInt()),
    label = "RobotPosition"
  )

  val wallColor = MaterialTheme.colorScheme.outline
  val robotColor = Color.Red
  val locationPointColor = Color.Black
  val servicePathColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) // Darker
  val labelColor = BrandPurple.toArgb()

  Canvas(
    modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
  ) {
    val cellSize = size.width / gridSize

    blockedNodes.forEach { node ->
      drawRect(
        color = wallColor,
        topLeft = Offset((node.x - 1) * cellSize, (node.y - 1) * cellSize),
        size = Size(cellSize, cellSize)
      )
    }

    locations.forEach { loc ->
      drawCircle(
        color = locationPointColor,
        radius = cellSize * 0.6f,
        center = Offset((loc.x - 0.5f) * cellSize, (loc.y - 0.5f) * cellSize)
      )
      
      loc.label?.let { label ->
          val textPaint = android.graphics.Paint().apply {
              color = labelColor
              textSize = cellSize * 4.0f
              isFakeBoldText = true
              textAlign = android.graphics.Paint.Align.CENTER
          }

          val textBounds = android.graphics.Rect()
          textPaint.getTextBounds(label, 0, label.length, textBounds)

          drawContext.canvas.nativeCanvas.drawText(
              label,
              (loc.x - 0.5f) * cellSize,
              (loc.y + 4.5f) * cellSize,
              textPaint
          )
      }
    }

    activeTask?.let { task ->
        if (task.status == TaskStatus.IN_TRANSIT || task.status == TaskStatus.DISPATCHED) {
            if (task.servicePath.size > 1) {
                val points = task.servicePath.map { Offset((it.x - 0.5f) * cellSize, (it.y - 0.5f) * cellSize) }
                drawPath(
                    path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(points.first().x, points.first().y)
                        points.drop(1).forEach { lineTo(it.x, it.y) }
                    },
                    color = servicePathColor,
                    style = Stroke(width = cellSize * 0.8f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f))
                )
            }
            if (task.path.size > 1) {
                val points = task.path.map { Offset((it.x - 0.5f) * cellSize, (it.y - 0.5f) * cellSize) }
                drawPath(
                    path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(points.first().x, points.first().y)
                        points.drop(1).forEach { lineTo(it.x, it.y) }
                    },
                    color = BrandPurple,
                    style = Stroke(width = cellSize * 0.6f, cap = StrokeCap.Round)
                )
            }
        }
    }

    // Draw robot as a circle with a border
    drawCircle(
      color = robotColor,
      radius = cellSize * 1.2f,
      center = Offset((animatedRobotOffset.x - 0.5f) * cellSize, (animatedRobotOffset.y - 0.5f) * cellSize)
    )
    drawCircle(
      color = Color.White,
      radius = cellSize * 1.2f,
      center = Offset((animatedRobotOffset.x - 0.5f) * cellSize, (animatedRobotOffset.y - 0.5f) * cellSize),
      style = Stroke(width = cellSize * 0.3f)
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun RobotMapViewPreview() {
    DeliverzTheme {
        val sampleTask = DeliveryTask(
            id = "1",
            createdAt = System.currentTimeMillis(),
            priority = Priority.NORMAL,
            type = TaskType.DELIVERY,
            packageName = "Medication",
            origin = GridPosition(10, 10),
            destination = GridPosition(50, 50),
            status = TaskStatus.IN_TRANSIT,
            path = listOf(
                GridPosition(10, 10),
                GridPosition(20, 10),
                GridPosition(20, 30),
                GridPosition(40, 30),
                GridPosition(40, 50),
                GridPosition(50, 50)
            ),
            servicePath = listOf(
                GridPosition(5, 5),
                GridPosition(10, 10)
            ),
            estimatedArrivalSeconds = 300
        )

        RobotMapView(
            robotPosition = GridPosition(30, 30),
            activeTask = sampleTask,
            locations = listOf(
                GridPosition(10, 10, "Pharmacy"),
                GridPosition(50, 50, "ICU"),
                GridPosition(80, 20, "Lab")
            ),
            modifier = Modifier.size(400.dp)
        )
    }
}
