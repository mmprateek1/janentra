package com.example.visionavi

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

class VoiceAssistant(
    private val context: Context,
    private val onCommandReceived: (VoiceCommand) -> Unit
) : RecognitionListener {

    private val speechRecognizer: SpeechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
    private val recognizerIntent: Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
    }

    init {
        speechRecognizer.setRecognitionListener(this)
    }

    fun startListening() {
        speechRecognizer.startListening(recognizerIntent)
    }

    fun stopListening() {
        speechRecognizer.stopListening()
    }

    override fun onResults(results: Bundle?) {
        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        val text = matches?.get(0)?.lowercase() ?: ""

        val command = when {
            text.contains("stop") || text.contains("exit") -> VoiceCommand.Stop
            text.contains("analyze") || text.contains("environment") || text.contains("where am i") -> VoiceCommand.Analyze
            text.contains("start") || text.contains("detect") -> VoiceCommand.Start
            text.contains("navigate to") || text.contains("go to") || text.contains("find") -> {
                val destination = text.substringAfter("navigate to", "")
                    .substringAfter("go to", "")
                    .substringAfter("find", "").trim()
                
                val mappedTarget = when {
                    destination.contains("home") -> "exit"
                    destination.contains("bedroom") -> "bed"
                    destination.contains("kitchen") -> "dining table"
                    destination.contains("washroom") || destination.contains("toilet") -> "toilet"
                    else -> destination
                }
                VoiceCommand.Navigate(mappedTarget)
            }
            text.contains("save person as") || text.contains("add person") -> {
                val name = text.substringAfter("save person as", "")
                    .substringAfter("add person", "").trim()
                VoiceCommand.SaveFace(name)
            }
            else -> VoiceCommand.Unknown
        }
        onCommandReceived(command)
    }

    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onError(error: Int) {}
    override fun onPartialResults(partialResults: Bundle?) {}
    override fun onEvent(eventType: Int, params: Bundle?) {}

    fun shutdown() {
        speechRecognizer.destroy()
    }
}

sealed class VoiceCommand {
    object Start : VoiceCommand()
    object Stop : VoiceCommand()
    object Analyze : VoiceCommand()
    object Unknown : VoiceCommand()
    data class Navigate(val destination: String) : VoiceCommand()
    data class SaveFace(val name: String) : VoiceCommand()
}
