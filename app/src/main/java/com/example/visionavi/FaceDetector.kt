package com.example.visionavi

import android.content.Context
import android.graphics.Bitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions

class FaceDetector(private val context: Context) : Detector {

    private var detector: com.google.mlkit.vision.face.FaceDetector? = null

    override fun setup() {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .build()
        detector = FaceDetection.getClient(options)
    }

    override fun detect(bitmap: Bitmap): List<DetectionResult> {
        val mlDetector = detector ?: return emptyList()
        val image = InputImage.fromBitmap(bitmap, 0)
        
        return try {
            val task = mlDetector.process(image)
            val faces = Tasks.await(task)
            faces.map { face ->
                DetectionResult(
                    face.boundingBox.let { android.graphics.RectF(it) },
                    "Face",
                    1.0f
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    override fun clear() {
        detector?.close()
        detector = null
    }
}
