package com.example.visionavi

enum class Direction {
    STOP, MOVE_LEFT, MOVE_RIGHT, MOVE_FORWARD
}

class DecisionEngine {

    fun process(results: List<DetectionResult>, screenWidth: Float): Direction {
        if (results.isEmpty()) return Direction.MOVE_FORWARD

        val closestObject = results.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() } 
            ?: return Direction.MOVE_FORWARD

        val box = closestObject.boundingBox
        val centerX = box.centerX()

        val leftThreshold = screenWidth * 0.3f
        val rightThreshold = screenWidth * 0.7f

        return when {
            centerX in leftThreshold..rightThreshold -> Direction.STOP
            centerX < leftThreshold -> Direction.MOVE_LEFT
            else -> Direction.MOVE_RIGHT
        }
    }
}
