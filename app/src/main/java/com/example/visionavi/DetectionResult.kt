package com.example.visionavi

import android.graphics.RectF

data class DetectionResult(
    val boundingBox: RectF,
    val className: String,
    val score: Float
)
