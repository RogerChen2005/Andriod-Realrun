package com.example.andriod_realrun.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.andriod_realrun.routes.RouteViewModel
import java.util.Locale

@Composable
fun SettingsScreen(routeViewModel: RouteViewModel) {
    val velocity by routeViewModel.velocityMetersPerSecond.collectAsState()
    val speedWaggle by routeViewModel.speedWaggleMetersPerSecond.collectAsState()
    val positionWaggle by routeViewModel.positionWaggleMeters.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("Motion Settings", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))

        MotionSliderItem(
            title = "Velocity",
            subtitle = "Base moving speed (m/s)",
            value = velocity.toFloat(),
            valueText = String.format(Locale.US, "%.1f m/s", velocity),
            valueRange = 0f..12f,
            steps = 23,
            onValueChange = { routeViewModel.updateVelocityMetersPerSecond(it.toDouble()) }
        )

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(12.dp))

        MotionSliderItem(
            title = "Speed Waggle",
            subtitle = "Random speed variation range (m/s)",
            value = speedWaggle.toFloat(),
            valueText = String.format(Locale.US, "%.1f m/s", speedWaggle),
            valueRange = 0f..6f,
            steps = 23,
            onValueChange = { routeViewModel.updateSpeedWaggleMetersPerSecond(it.toDouble()) }
        )

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(12.dp))

        MotionSliderItem(
            title = "Position Waggle",
            subtitle = "Random coordinate jitter radius (m)",
            value = positionWaggle.toFloat(),
            valueText = String.format(Locale.US, "%.1f m", positionWaggle),
            valueRange = 0f..20f,
            steps = 39,
            onValueChange = { routeViewModel.updatePositionWaggleMeters(it.toDouble()) }
        )
    }
}

@Composable
private fun MotionSliderItem(
    title: String,
    subtitle: String,
    value: Float,
    valueText: String,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
) {
    Card {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(8.dp))
            Text(valueText, style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps
            )
        }
    }
}

