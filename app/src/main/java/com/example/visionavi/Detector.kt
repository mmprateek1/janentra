package com.example.visionavi

import android.graphics.Bitmap

interface Detector {
    fun setup()
    fun detect(bitmap: Bitmap): List<DetectionResult>
    fun clear()
}
