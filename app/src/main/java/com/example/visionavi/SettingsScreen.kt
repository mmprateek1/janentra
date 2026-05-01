package com.example.visionavi

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    settingsManager: SettingsManager
) {
    val sensitivity by settingsManager.sensitivity.collectAsState(initial = 0.5f)
    val voiceSpeed by settingsManager.voiceSpeed.collectAsState(initial = 1.0f)
    val vibrationIntensity by settingsManager.vibrationIntensity.collectAsState(initial = 1.0f)
    val safetyMode by settingsManager.safetyMode.collectAsState(initial = false)
    
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Safety Mode
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Safety Mode", style = MaterialTheme.typography.titleMedium)
                    Text("Focus on obstacles in your path", style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = safetyMode,
                    onCheckedChange = { scope.launch { settingsManager.toggleSafetyMode(it) } }
                )
            }

            HorizontalDivider()

            // Sensitivity
            Column {
                Text("Detection Sensitivity: ${(sensitivity * 100).toInt()}%")
                Slider(
                    value = sensitivity,
                    onValueChange = { scope.launch { settingsManager.updateSensitivity(it) } }
                )
            }

            // Voice Speed
            Column {
                Text("Voice Speed: ${"%.1f".format(voiceSpeed)}x")
                Slider(
                    value = voiceSpeed,
                    onValueChange = { scope.launch { settingsManager.updateVoiceSpeed(it) } },
                    valueRange = 0.5f..2.0f
                )
            }

            // Vibration Intensity
            Column {
                Text("Vibration Intensity: ${(vibrationIntensity * 100).toInt()}%")
                Slider(
                    value = vibrationIntensity,
                    onValueChange = { scope.launch { settingsManager.updateVibrationIntensity(it) } }
                )
            }
        }
    }
}
