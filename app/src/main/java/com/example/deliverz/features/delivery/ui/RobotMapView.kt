package com.example.deliverz.features.delivery.ui

import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import com.example.deliverz.core.pathfinding.HospitalMap
import com.example.deliverz.core.util.RobotConstants
import com.example.deliverz.features.delivery.domain.model.DeliveryTask
import com.example.deliverz.core.pathfinding.GridPosition
import com.example.deliverz.features.delivery.domain.model.TaskStatus

import androidx.compose.ui.tooling.preview.Preview
import com.example.deliverz.theme.DeliverzTheme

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
  val purpleColor = Color(0xFF7E57C2)
  val labelColor = purpleColor.toArgb()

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
        radius = cellSize * 0.8f,
        center = Offset((loc.x - 0.5f) * cellSize, (loc.y - 0.5f) * cellSize)
      )
      
      loc.label?.let { label ->
          drawContext.canvas.nativeCanvas.drawText(
              label,
              (loc.x - 0.5f) * cellSize,
              (loc.y + 4.0f) * cellSize,
              android.graphics.Paint().apply {
                  color = labelColor
                  textSize = cellSize * 5.0f
                  isFakeBoldText = true
                  textAlign = android.graphics.Paint.Align.CENTER
              }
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
                    color = purpleColor,
                    style = Stroke(width = cellSize * 0.6f, cap = StrokeCap.Round)
                )
            }
        }
    }

    drawRect(
      color = robotColor,
      topLeft = Offset((animatedRobotOffset.x - 1) * cellSize, (animatedRobotOffset.y - 1) * cellSize),
      size = Size(cellSize * 2.0f, cellSize * 2.0f)
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun RobotMapViewPreview() {
    DeliverzTheme {
        RobotMapView(
            robotPosition = GridPosition(10, 10),
            activeTask = null,
            locations = listOf(GridPosition(10, 15, "Pharmacy"))
        )
    }
}
