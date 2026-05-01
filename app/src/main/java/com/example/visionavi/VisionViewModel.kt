package com.example.visionavi

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VisionViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(VisionUiState())
    val uiState: StateFlow<VisionUiState> = _uiState

    private var activeMode: DetectionMode? = null
    private var navigationTarget: String? = null
    private var frameCounter = 0
    private val frameSkipRate = 3 // Process every 3rd frame for stability and performance
    private var lastFaceDetectedTime = 0L
    private val faceFeedbackCooldown = 5000L // 5 seconds between naming unknown person

    private val yoloDetector = YoloObjectDetector(application)
    private val faceDetector = FaceDetector(application)
    private val feedbackManager = FeedbackManager(application)
    private val decisionEngine = DecisionEngine()
    private val environmentAnalyzer = EnvironmentAnalyzer(application)
    private val settingsManager = SettingsManager(application)
    private val faceManager = FaceManager(application)
    private var voiceAssistant: VoiceAssistant? = null

    init {
        viewModelScope.launch {
            settingsManager.voiceSpeed.collect { feedbackManager.setVoiceSpeed(it) }
        }
        viewModelScope.launch {
            settingsManager.safetyMode.collect { _uiState.value = _uiState.value.copy(isSafetyMode = it) }
        }
        viewModelScope.launch {
            settingsManager.vibrationIntensity.collect { feedbackManager.setVibrationIntensity(it) }
        }
        viewModelScope.launch {
            settingsManager.sensitivity.collect { yoloDetector.setSensitivity(it) }
        }
        yoloDetector.setup()
        faceDetector.setup()
        setupVoiceAssistant()
    }

    private fun setupVoiceAssistant() {
        voiceAssistant = VoiceAssistant(getApplication()) { command ->
            handleVoiceCommand(command)
        }
    }

    private fun handleVoiceCommand(command: VoiceCommand) {
        when (command) {
            is VoiceCommand.Analyze -> analyzeEnvironment()
            is VoiceCommand.Stop -> {
                feedbackManager.speak("Stopping detection")
                setMode(null)
            }
            is VoiceCommand.Start -> {
                feedbackManager.speak("Detection active")
                setMode(DetectionMode.OBJECT_DETECTION)
            }
            is VoiceCommand.Navigate -> {
                navigationTarget = command.destination
                setMode(DetectionMode.FULL_ASSISTANCE)
                feedbackManager.speak("Navigating to ${command.destination}. Please start walking.")
            }
            is VoiceCommand.SaveFace -> {
                saveCurrentFace(command.name)
            }
            is VoiceCommand.Unknown -> {
                feedbackManager.speak("I didn't catch that. Please try again.")
            }
        }
    }

    fun startListening() {
        feedbackManager.speak("Listening for command")
        voiceAssistant?.startListening()
    }

    fun setMode(mode: DetectionMode?) {
        // Immediate cleanup for responsive UI
        if (mode == null) {
            _uiState.value = _uiState.value.copy(activeMode = null, results = emptyList())
            navigationTarget = null
            feedbackManager.stopAllSpeech()
            feedbackManager.speak("Main menu")
        }
        
        activeMode = mode
        if (mode != DetectionMode.FULL_ASSISTANCE) {
            navigationTarget = null
        }
        
        // Update state flow immediately
        _uiState.value = _uiState.value.copy(activeMode = mode)

        if (mode != null) {
            val modeName = when(mode) {
                DetectionMode.OBJECT_DETECTION -> "Object Navigation"
                DetectionMode.FULL_ASSISTANCE -> "Path Navigation"
                DetectionMode.FACE_DETECTION -> "Face Analysis"
                DetectionMode.ENVIRONMENTAL_ANALYSIS -> "Environmental Analysis"
            }
            feedbackManager.speak("Starting $modeName")
            
            // If environmental analysis, trigger it after a small delay to let camera warm up
            if (mode == DetectionMode.ENVIRONMENTAL_ANALYSIS) {
                viewModelScope.launch {
                    kotlinx.coroutines.delay(2000)
                    analyzeEnvironment()
                }
            }
        }
    }

    fun processImage(bitmap: Bitmap) {
        val mode = activeMode ?: return
        
        // Industry-standard frame skipping
        frameCounter++
        if (frameCounter % frameSkipRate != 0) return

        viewModelScope.launch(Dispatchers.Default) {
            val objectResults = if (mode == DetectionMode.FULL_ASSISTANCE || 
                mode == DetectionMode.OBJECT_DETECTION || 
                mode == DetectionMode.ENVIRONMENTAL_ANALYSIS) {
                val results = yoloDetector.detect(bitmap)
                if (_uiState.value.isSafetyMode) {
                    results.filter { it.boundingBox.centerX() in (bitmap.width * 0.25f)..(bitmap.width * 0.75f) }
                } else results
            } else emptyList()

            val faceResults = if (mode == DetectionMode.FULL_ASSISTANCE || 
                mode == DetectionMode.FACE_DETECTION || 
                mode == DetectionMode.ENVIRONMENTAL_ANALYSIS) {
                faceDetector.detect(bitmap)
            } else emptyList()

            val allResults = objectResults + faceResults
            
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(
                    results = allResults,
                    frameWidth = bitmap.width,
                    frameHeight = bitmap.height
                )
            }

            // In Environmental Analysis mode, we don't want continuous repetitive labels.
            // It's handled by a snapshot trigger.
            if (mode != DetectionMode.ENVIRONMENTAL_ANALYSIS) {
                handleAILogic(mode, objectResults, faceResults, bitmap)
            }
        }
    }

    private fun handleAILogic(mode: DetectionMode, objectResults: List<DetectionResult>, faceResults: List<DetectionResult>, bitmap: Bitmap) {
        if (mode == DetectionMode.OBJECT_DETECTION) {
            if (objectResults.isNotEmpty()) {
                val closest = objectResults.maxBy { it.boundingBox.width() * it.boundingBox.height() }
                feedbackManager.speak("There is a ${closest.className} in front of you.")
            }
        } else if (mode == DetectionMode.FULL_ASSISTANCE) {
            handlePathNavigation(objectResults, bitmap.width.toFloat())
        }
        
        if (mode == DetectionMode.FACE_DETECTION && faceResults.isNotEmpty()) {
            val identifiedName = faceManager.identifyFace(bitmap) 
            if (identifiedName != null) {
                feedbackManager.speak("$identifiedName is in front of you.")
            } else {
                val currentTime = System.currentTimeMillis()
                if (currentTime - lastFaceDetectedTime > faceFeedbackCooldown) {
                    lastFaceDetectedTime = currentTime
                    feedbackManager.speak("An unknown person is in front of you. Tap the screen to name this person.")
                }
            }
        }
    }

    fun saveCurrentFace(name: String) {
        // In a real implementation, we would extract the face from the last processed frame
        // For this demo, we simulate saving the name
        viewModelScope.launch {
            faceManager.saveFace(name, Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888))
            feedbackManager.speak("Face saved for $name")
        }
    }

    private fun handlePathNavigation(results: List<DetectionResult>, screenWidth: Float) {
        val target = navigationTarget
        
        if (target != null) {
            val targetMatch = results.find { it.className.lowercase().contains(target.lowercase()) }
            if (targetMatch != null) {
                val box = targetMatch.boundingBox
                val areaRatio = (box.width() * box.height()) / (screenWidth * screenWidth * 0.75f)
                
                // Directional guidance toward the target
                val centerX = box.centerX()
                val leftThreshold = screenWidth * 0.35f
                val rightThreshold = screenWidth * 0.65f
                
                when {
                    areaRatio > 0.35f -> {
                        feedbackManager.speak("You have reached the $target.")
                        navigationTarget = null
                        return
                    }
                    centerX < leftThreshold -> feedbackManager.speak("$target is on your left. Turn left.")
                    centerX > rightThreshold -> feedbackManager.speak("$target is on your right. Turn right.")
                    else -> feedbackManager.speak("$target is straight ahead. Continue moving.")
                }
                return // Found target, skip general obstacle avoidance for a moment or prioritize target
            }
        }

        val direction = decisionEngine.process(results, screenWidth)
        if (results.isEmpty()) {
            feedbackManager.speak("Path is clear. Go straight.")
        } else {
            val closest = results.maxBy { it.boundingBox.width() * it.boundingBox.height() }
            val box = closest.boundingBox
            val areaRatio = (box.width() * box.height()) / (screenWidth * screenWidth * 0.75f)

            if (areaRatio > 0.45f) {
                feedbackManager.speak("Stop! ${closest.className} is blocking your path.")
                feedbackManager.provideFeedback(direction, closest.className)
            } else {
                when (direction) {
                    Direction.MOVE_FORWARD -> feedbackManager.speak("Go straight.")
                    Direction.MOVE_LEFT -> feedbackManager.speak("Obstacle ahead. Turn slightly left.")
                    Direction.MOVE_RIGHT -> feedbackManager.speak("Obstacle ahead. Turn slightly right.")
                    Direction.STOP -> feedbackManager.speak("Path blocked. Please stop.")
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        yoloDetector.clear()
        faceDetector.clear()
        feedbackManager.shutdown()
        environmentAnalyzer.shutdown()
        voiceAssistant?.shutdown()
    }

    fun analyzeEnvironment() {
        viewModelScope.launch {
            val results = _uiState.value.results
            // Separate faces from general objects for specific counts
            val faceResults = results.filter { it.className.lowercase() == "face" || it.className.lowercase() == "person" }
            val objectResults = results.filter { it.className.lowercase() != "face" }
            
            val analysis = environmentAnalyzer.analyze(objectResults, faceResults)
            feedbackManager.speak(analysis)
        }
    }
}

data class VisionUiState(
    val results: List<DetectionResult> = emptyList(),
    val frameWidth: Int = 1,
    val frameHeight: Int = 1,
    val isSafetyMode: Boolean = false,
    val activeMode: DetectionMode? = null
)
