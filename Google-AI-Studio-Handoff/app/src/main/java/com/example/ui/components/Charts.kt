package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
fun CorporateDonutChart(
    data: Map<String, Double>,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    centerText: String = ""
) {
    val total = data.values.sum()
    if (total == 0.0) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("No Data", color = Color.Gray, fontSize = 12.sp)
        }
        return
    }
    
    val sweepAngles = data.values.map { (it / total).toFloat() * 360f }
    val animatedProgress = remember { Animatable(0f) }
    
    LaunchedEffect(data) {
        animatedProgress.animateTo(1f, animationSpec = tween(1000))
    }
    
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            var startAngle = -90f
            sweepAngles.forEachIndexed { index, sweep ->
                val currentSweep = (sweep.toFloat() * animatedProgress.value)
                drawArc(
                    color = colors.getOrElse(index) { Color.Gray },
                    startAngle = startAngle,
                    sweepAngle = currentSweep,
                    useCenter = false,
                    style = Stroke(width = size.minDimension * 0.15f, cap = StrokeCap.Round),
                    size = Size(size.width * 0.8f, size.height * 0.8f),
                    topLeft = Offset(size.width * 0.1f, size.height * 0.1f)
                )
                startAngle += currentSweep
            }
        }
        if (centerText.isNotBlank()) {
            Text(
                text = centerText,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun CorporateBarChart(
    data: Map<String, Pair<Double, Double>>, // Asset -> Invested, Current
    modifier: Modifier = Modifier
) {
    if (data.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("No Data", color = Color.Gray, fontSize = 12.sp)
        }
        return
    }
    
    val maxVal = data.values.maxOf { maxOf(it.first, it.second) }
    val animatedProgress = remember { Animatable(0f) }
    
    LaunchedEffect(data) {
        animatedProgress.animateTo(1f, animationSpec = tween(1000))
    }
    
    Canvas(modifier = modifier) {
        val barWidth = size.width / (data.size * 3f)
        val space = barWidth * 0.5f
        
        var xOffset = space
        
        data.values.forEach { (invested, current) ->
            val height1 = if (maxVal > 0) (invested / maxVal) * size.height * animatedProgress.value else 0f
            val height2 = if (maxVal > 0) (current / maxVal) * size.height * animatedProgress.value else 0f
            
            // Draw Invested Bar
            drawRoundRect(
                color = Color(0xFF94A3B8), // Slate Gray
                topLeft = Offset(xOffset, size.height - height1.toFloat()),
                size = Size(barWidth, height1.toFloat()),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
            
            xOffset += barWidth
            
            // Draw Current Bar
            drawRoundRect(
                color = if (current >= invested) Color(0xFF10B981) else Color(0xFFEF4444),
                topLeft = Offset(xOffset, size.height - height2.toFloat()),
                size = Size(barWidth, height2.toFloat()),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
            
            xOffset += barWidth + space * 2
        }
    }
}

@Composable
fun CorporateLineChart(
    dataPoints: List<Double>,
    modifier: Modifier = Modifier,
    lineColor: Color = Color(0xFFD4AF37) // Gold
) {
    if (dataPoints.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("No Data", color = Color.Gray, fontSize = 12.sp)
        }
        return
    }
    
    val maxVal = dataPoints.maxOrNull() ?: 0.0
    val minVal = dataPoints.minOrNull() ?: 0.0
    val range = if (maxVal == minVal) 1.0 else maxVal - minVal
    
    val animatedProgress = remember { Animatable(0f) }
    LaunchedEffect(dataPoints) {
        animatedProgress.animateTo(1f, animationSpec = tween(1000))
    }
    
    Canvas(modifier = modifier) {
        if (dataPoints.size < 2) return@Canvas
        
        val stepX = size.width / (dataPoints.size - 1)
        
        val path = Path()
        var currentX = 0f
        
        dataPoints.forEachIndexed { index, value ->
            val y = size.height - (((value - minVal) / range) * size.height * animatedProgress.value).toFloat()
            if (index == 0) {
                path.moveTo(currentX, y)
            } else {
                path.lineTo(currentX, y)
            }
            
            drawCircle(
                color = lineColor,
                radius = 4.dp.toPx(),
                center = Offset(currentX, y)
            )
            currentX += stepX
        }
        
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
