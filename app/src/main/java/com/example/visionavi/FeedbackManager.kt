package com.example.visionavi

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import java.util.Locale

class FeedbackManager(private val context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isTtsInitialized = false
    private var lastFeedbackTime = 0L
    private val cooldownMs = 1000L
    private var vibrationIntensity = 1.0f
    private var lastSpokenText: String = ""

    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        vibratorManager.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    init {
        tts = TextToSpeech(context, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale.US)
            if (result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED) {
                isTtsInitialized = true
                tts?.setSpeechRate(0.85f) // Calmer, slightly slower speech
            }
        }
    }

    fun speak(text: String) {
        if (!isTtsInitialized) return
        
        // Prevent cutting off sentences: wait for the current one to finish
        if (tts?.isSpeaking == true) return
        
        // Don't repeat identical feedback too quickly
        if (text == lastSpokenText) return

        lastSpokenText = text
        tts?.speak(text, TextToSpeech.QUEUE_ADD, null, "feedback_id")
    }

    fun provideFeedback(direction: Direction, className: String? = null) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastFeedbackTime < cooldownMs) return
        
        // Safety check to avoid interrupting current speech
        if (tts?.isSpeaking == true) return
        
        lastFeedbackTime = currentTime

        val message = when (direction) {
            Direction.STOP -> {
                vibratePattern(longArrayOf(0, 500))
                "Stop. ${className ?: "Obstacle"} is right in front of you."
            }
            Direction.MOVE_LEFT -> {
                vibratePattern(longArrayOf(0, 150))
                "${className ?: "Obstacle"} is on your right. Move left."
            }
            Direction.MOVE_RIGHT -> {
                vibratePattern(longArrayOf(0, 150))
                "${className ?: "Obstacle"} is on your left. Move right."
            }
            Direction.MOVE_FORWARD -> "Path is clear."
        }

        speak(message)
    }

    fun provideFaceFeedback(faceName: String) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastFeedbackTime < cooldownMs) return
        lastFeedbackTime = currentTime
        speak("$faceName is in front of you.")
    }

    fun setVoiceSpeed(speed: Float) {
        if (isTtsInitialized) {
            tts?.setSpeechRate(speed)
        }
    }

    fun setVibrationIntensity(intensity: Float) {
        this.vibrationIntensity = intensity
    }

    private fun vibratePattern(pattern: LongArray) {
        if (!vibrator.hasVibrator()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(pattern, -1)
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
    }

    fun stopAllSpeech() {
        tts?.stop()
        lastSpokenText = ""
    }
}
