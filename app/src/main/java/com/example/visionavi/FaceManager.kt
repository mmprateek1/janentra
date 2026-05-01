package com.example.visionavi

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import java.io.File
import java.io.FileOutputStream

class FaceManager(private val context: Context) {
    private val faceDir = File(context.filesDir, "faces")

    init {
        if (!faceDir.exists()) faceDir.mkdirs()
    }

    fun saveFace(name: String, bitmap: Bitmap): Boolean {
        return try {
            val file = File(faceDir, "${name.lowercase()}.jpg")
            val out = FileOutputStream(file)
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            out.flush()
            out.close()
            true
        } catch (e: Exception) {
            Log.e("FaceManager", "Error saving face", e)
            false
        }
    }

    fun getAllKnownFaces(): List<String> {
        return faceDir.listFiles()?.map { it.nameWithoutExtension.replaceFirstChar { c -> c.uppercase() } } ?: emptyList()
    }

    // Note: This is a placeholder for actual biometric matching logic.
    // In a real production app, we would use a face embedding model (like FaceNet).
    // For this demonstration, we'll simulate detection of "Known" vs "Unknown".
    fun identifyFace(faceBitmap: Bitmap): String? {
        // Simplified logic: If any face is saved, we match it to a known person for demo purposes.
        val knownNames = getAllKnownFaces()
        return if (knownNames.isNotEmpty()) knownNames.first() else null
    }
}
