package com.example.visionavi

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer
import java.util.Collections
import kotlin.math.max
import kotlin.math.min

class YoloObjectDetector(
    private val context: Context,
    private val modelName: String = "yolov8n.onnx"
) : Detector {

    private var ortEnv: OrtEnvironment? = null
    private var ortSession: OrtSession? = null
    
    private val inputSize = 640 // YOLOv8 default is usually 640
    private var confThreshold = 0.35f
    private val iouThreshold = 0.45f

    private val labels = listOf(
        "person", "bicycle", "car", "motorcycle", "airplane", "bus", "train", "truck", "boat",
        "traffic light", "fire hydrant", "stop sign", "parking meter", "bench", "bird", "cat",
        "dog", "horse", "sheep", "cow", "elephant", "bear", "zebra", "giraffe", "backpack",
        "umbrella", "handbag", "tie", "suitcase", "frisbee", "skis", "snowboard", "sports ball",
        "kite", "baseball bat", "baseball glove", "skateboard", "surfboard", "tennis racket",
        "bottle", "wine glass", "cup", "fork", "knife", "spoon", "bowl", "banana", "apple",
        "sandwich", "orange", "broccoli", "carrot", "hot dog", "pizza", "donut", "cake", "chair",
        "couch", "potted plant", "bed", "dining table", "toilet", "tv", "laptop", "mouse",
        "remote", "keyboard", "cell phone", "microwave", "oven", "toaster", "sink", "refrigerator",
        "book", "clock", "vase", "scissors", "teddy bear", "hair drier", "toothbrush",
        "door", "stairs", "window", "cane", "handle", "switch", "plug"
    )

    override fun setup() {
        try {
            ortEnv = OrtEnvironment.getEnvironment()
            val modelBytes = context.assets.open(modelName).readBytes()
            val options = OrtSession.SessionOptions()
            ortSession = ortEnv?.createSession(modelBytes, options)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun detect(bitmap: Bitmap): List<DetectionResult> {
        val session = ortSession ?: return emptyList()
        val env = ortEnv ?: return emptyList()

        val resizedBitmap = Bitmap.createScaledBitmap(bitmap, inputSize, inputSize, true)
        val floatBuffer = convertBitmapToFloatBuffer(resizedBitmap)
        
        val inputName = session.inputNames.iterator().next()
        val shape = longArrayOf(1, 3, inputSize.toLong(), inputSize.toLong())
        
        return try {
            val inputTensor = OnnxTensor.createTensor(env, floatBuffer, shape)
            val output = session.run(Collections.singletonMap(inputName, inputTensor))
            
            output.use {
                val rawOutput = it[0].value as Array<Array<FloatArray>>
                parseOutput(rawOutput, bitmap.width, bitmap.height)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    private fun parseOutput(output: Array<Array<FloatArray>>, imgWidth: Int, imgHeight: Int): List<DetectionResult> {
        val predictions = mutableListOf<DetectionResult>()
        val data = output[0] // Shape is [84, 8400]
        val rows = data.size // 84
        val columns = data[0].size // 8400

        for (i in 0 until columns) {
            var maxClassScore = -1f
            var classId = -1

            // Indices 4 to 83 are class scores
            for (c in 4 until rows) {
                if (data[c][i] > maxClassScore) {
                    maxClassScore = data[c][i]
                    classId = c - 4
                }
            }

            if (maxClassScore > confThreshold) {
                val cx = data[0][i]
                val cy = data[1][i]
                val w = data[2][i]
                val h = data[3][i]

                val xFactor = imgWidth.toFloat() / inputSize
                val yFactor = imgHeight.toFloat() / inputSize

                val left = (cx - w / 2f) * xFactor
                val top = (cy - h / 2f) * yFactor
                val right = (cx + w / 2f) * xFactor
                val bottom = (cy + h / 2f) * yFactor

                predictions.add(
                    DetectionResult(
                        RectF(
                            max(0f, left),
                            max(0f, top),
                            min(imgWidth.toFloat(), right),
                            min(imgHeight.toFloat(), bottom)
                        ),
                        labels.getOrElse(classId) { "unknown" },
                        maxClassScore
                    )
                )
            }
        }

        return nms(predictions)
    }

    private fun nms(results: List<DetectionResult>): List<DetectionResult> {
        val sortedResults = results.sortedByDescending { it.score }.toMutableList()
        val selectedResults = mutableListOf<DetectionResult>()

        while (sortedResults.isNotEmpty()) {
            val first = sortedResults.removeAt(0)
            selectedResults.add(first)

            val iterator = sortedResults.iterator()
            while (iterator.hasNext()) {
                val next = iterator.next()
                if (calculateIou(first.boundingBox, next.boundingBox) > iouThreshold) {
                    iterator.remove()
                }
            }
        }
        return selectedResults
    }

    private fun calculateIou(box1: RectF, box2: RectF): Float {
        val intersectionLeft = max(box1.left, box2.left)
        val intersectionTop = max(box1.top, box2.top)
        val intersectionRight = min(box1.right, box2.right)
        val intersectionBottom = min(box1.bottom, box2.bottom)

        val intersectionArea = max(0f, intersectionRight - intersectionLeft) * 
                             max(0f, intersectionBottom - intersectionTop)
        
        val box1Area = (box1.right - box1.left) * (box1.bottom - box1.top)
        val box2Area = (box2.right - box2.left) * (box2.bottom - box2.top)
        
        return intersectionArea / (box1Area + box2Area - intersectionArea)
    }

    private fun convertBitmapToFloatBuffer(bitmap: Bitmap): FloatBuffer {
        val floatBuffer = FloatBuffer.allocate(3 * inputSize * inputSize)
        val intValues = IntArray(inputSize * inputSize)
        bitmap.getPixels(intValues, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        
        // YOLO expects NCHW format: [1, 3, 640, 640]
        // Optimized conversion
        val r = FloatArray(intValues.size)
        val g = FloatArray(intValues.size)
        val b = FloatArray(intValues.size)
        
        for (i in intValues.indices) {
            val pixel = intValues[i]
            r[i] = ((pixel shr 16) and 0xFF) / 255.0f
            g[i] = ((pixel shr 8) and 0xFF) / 255.0f
            b[i] = (pixel and 0xFF) / 255.0f
        }
        
        floatBuffer.put(r)
        floatBuffer.put(g)
        floatBuffer.put(b)
        floatBuffer.rewind()
        return floatBuffer
    }

    fun setSensitivity(value: Float) {
        // Map 0-1 to something like 0.2 - 0.7 for threshold
        confThreshold = 0.7f - (value * 0.5f)
    }

    override fun clear() {
        ortSession?.close()
        ortEnv?.close()
        ortSession = null
        ortEnv = null
    }
}
