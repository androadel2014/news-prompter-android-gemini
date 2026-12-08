package com.andrewmetry.newspromptergemini.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TextDirectionUtils {

    fun isRtlText(text: String): Boolean {
        if (text.isBlank()) return false
        for (ch in text) {
            val dir = Character.getDirectionality(ch)
            when (dir) {
                Character.DIRECTIONALITY_RIGHT_TO_LEFT,
                Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return true
                Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return false
            }
        }
        return false
    }

    fun splitParagraphs(script: String): List<String> {
        val normalized = script.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) return emptyList()
        val byBlankLines = normalized
            .split(Regex("\n\\s*\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (byBlankLines.size > 1) return byBlankLines
        return normalized
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    fun formatDuration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun formatReadableDate(epochMillis: Long): String {
        val sdf = SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.US)
        return sdf.format(Date(epochMillis))
    }

    fun formatFileTimestamp(epochMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
        return sdf.format(Date(epochMillis))
    }
}
