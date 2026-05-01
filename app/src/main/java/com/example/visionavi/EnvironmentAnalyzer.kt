package com.example.visionavi

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

class EnvironmentAnalyzer(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
    
    private var currentLux = 0f

    init {
        lightSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_LIGHT) {
            currentLux = event.values[0]
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    fun analyze(results: List<DetectionResult>, faces: List<DetectionResult>): String {
        val lightLevel = when {
            currentLux < 10 -> "Dark"
            currentLux < 100 -> "Dim"
            else -> "Bright"
        }
        
        val counts = results.groupingBy { it.className }.eachCount()
        val personCount = faces.size
        
        val objectsDescription = if (counts.isNotEmpty()) {
            counts.entries.joinToString(", ") { "${it.value} ${it.key}${if (it.value > 1) "s" else ""}" }
        } else {
            "no major objects"
        }

        val peopleDescription = when (personCount) {
            0 -> "no people"
            1 -> "one person"
            else -> "$personCount people"
        }

        val objects = results.map { it.className }.distinct()
        val indoorScore = objects.count { it in listOf("chair", "table", "bed", "laptop", "cup", "bottle", "couch", "tv") }
        val outdoorScore = objects.count { it in listOf("car", "bicycle", "bus", "train", "truck", "traffic light", "stop sign") }
        
        val environment = if (indoorScore > outdoorScore) "Indoors" else if (outdoorScore > 0) "Outdoors" else "an open area"
        
        val summary = StringBuilder("Environmental Summary. ")
        summary.append("You are $environment. ")
        summary.append("I see $peopleDescription standing nearby. ")
        if (counts.isNotEmpty()) {
            summary.append("There are $objectsDescription around you. ")
        }
        summary.append("The lighting is $lightLevel.")
        
        return summary.toString()
    }

    fun shutdown() {
        sensorManager.unregisterListener(this)
    }
}
