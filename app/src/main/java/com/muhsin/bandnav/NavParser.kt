package com.muhsin.bandnav

import android.app.Notification
import android.os.Bundle
import java.util.Locale

object NavParser {

    data class NavInfo(
        val title: String,
        val body: String,
        val maneuver: String,
        val distanceMeters: Int
    )

    private val DISTANCE_REGEX = Regex("""(\d+(?:[.,]\d+)?)\s*(km|m)\b""", RegexOption.IGNORE_CASE)

    private var lastManeuver: String? = null
    private var lastDistanceMeters: Int = Int.MAX_VALUE
    private var lastVibrateTimeMs: Long = 0L
    private const val VIBRATE_COOLDOWN_MS = 10_000L // minimum 10 seconds between buzzes

    fun parse(extras: Bundle?): NavInfo? {
        if (extras == null) return null

        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val rawText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val rawSubText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()

        val combined = listOf(rawTitle, rawText, rawSubText)
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        if (combined.isEmpty()) return null

        val maneuver = parseManeuver(combined)
        val (distanceText, distanceMeters) = parseDistance(rawTitle)
            ?: parseDistance(rawText)
            ?: ("" to -1)

        val conciseTitle = if (distanceText.isNotEmpty()) "$maneuver $distanceText" else maneuver

        val bodyParts = mutableListOf<String>()
        if (rawText.isNotEmpty()) {
            bodyParts.add(rawText)
        } else if (rawTitle.isNotEmpty() && rawTitle != distanceText) {
            bodyParts.add(rawTitle)
        }
        if (rawSubText.isNotEmpty()) {
            bodyParts.add(rawSubText)
        }
        val body = bodyParts.joinToString(" · ")

        return NavInfo(
            title = conciseTitle,
            body = body,
            maneuver = maneuver,
            distanceMeters = distanceMeters
        )
    }

    fun shouldVibrate(maneuver: String, distanceMeters: Int): Boolean {
        val now = System.currentTimeMillis()
        val cooldownPassed = (now - lastVibrateTimeMs) >= VIBRATE_COOLDOWN_MS

        val maneuverChanged = lastManeuver != maneuver
        // Only buzz when crossing 100m before a turn (change 100 to whatever you prefer)
        val crossedThreshold = if (distanceMeters >= 0 && lastDistanceMeters != Int.MAX_VALUE) {
            lastDistanceMeters > 100 && distanceMeters <= 100
        } else {
            false
        }

        lastManeuver = maneuver
        if (distanceMeters >= 0) {
            lastDistanceMeters = distanceMeters
        } else if (maneuverChanged) {
            lastDistanceMeters = Int.MAX_VALUE
        }

        val shouldBuzz = (maneuverChanged || crossedThreshold) && cooldownPassed
        if (shouldBuzz) {
            lastVibrateTimeMs = now
        }
        return shouldBuzz
    }

    fun reset() {
        lastManeuver = null
        lastDistanceMeters = Int.MAX_VALUE
        lastVibrateTimeMs = 0L
    }

    private fun parseManeuver(text: String): String {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            lower.contains("u-turn") || lower.contains("putar balik") -> "U-TURN"
            lower.contains("roundabout") || lower.contains("bundaran") -> "BUNDAR"
            lower.contains("keep left") || lower.contains("tetap di kiri") -> "<- KIRI"
            lower.contains("keep right") || lower.contains("tetap di kanan") -> "-> KANAN"
            lower.contains("turn left") || lower.contains("belok kiri") -> "<-"
            lower.contains("turn right") || lower.contains("belok kanan") -> "->"
            else -> "LURUS"
        }
    }

    private fun parseDistance(text: String): Pair<String, Int>? {
        val match = DISTANCE_REGEX.find(text) ?: return null
        val valueStr = match.groupValues[1]
        val unit = match.groupValues[2].lowercase(Locale.ROOT)
        val numeric = valueStr.replace(',', '.').toDoubleOrNull() ?: return null
        val meters = if (unit == "km") (numeric * 1000).toInt() else numeric.toInt()
        return "$valueStr $unit" to meters
    }
}
