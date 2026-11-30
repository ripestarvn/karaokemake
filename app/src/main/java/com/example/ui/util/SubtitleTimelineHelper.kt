package com.example.ui.util

import com.example.data.TimedSyllable

data class LineSchedule(
    val lineIndex: Int,
    val syllables: List<TimedSyllable>,
    val rowSlot: Int, // 0 = Row 1 (Top), 1 = Row 2 (Bottom)
    val firstStartMs: Long,
    val lastEndMs: Long,
    val appearMs: Long,
    val disappearMs: Long
)

data class ActiveRowDisplay(
    val lineIndex: Int,
    val syllables: List<TimedSyllable>,
    val firstStartMs: Long,
    val lastEndMs: Long,
    val alpha: Float
)

data class DisplayRowsState(
    val row1: ActiveRowDisplay? = null,
    val row2: ActiveRowDisplay? = null
)

object SubtitleTimelineHelper {

    const val DEFAULT_LONG_GAP_RESET_MS = 10_000L

    fun buildLineSchedules(
        syncedSyllables: List<TimedSyllable>,
        layoutMode: String,
        stepInMs: Long,
        stepOutMs: Long,
        longGapResetMs: Long = DEFAULT_LONG_GAP_RESET_MS
    ): List<LineSchedule> {
        if (syncedSyllables.isEmpty()) return emptyList()

        val linesMap = syncedSyllables.groupBy { it.lineIndex }
        val sortedLineIndexes = linesMap.keys.sorted()

        data class RawLine(
            val lineIndex: Int,
            val syllables: List<TimedSyllable>,
            val rowSlot: Int,
            val firstStartMs: Long,
            val lastEndMs: Long
        )

        val rawLines = mutableListOf<RawLine>()
        var prevSlot = 0
        var prevEndMs = 0L

        sortedLineIndexes.forEachIndexed { idx, lineIdx ->
            val syls = linesMap[lineIdx]?.sortedBy { it.syllableIndex } ?: return@forEachIndexed
            if (syls.isEmpty()) return@forEachIndexed

            val firstStart = syls.minOf { it.startTimeMs }
            val lastEnd = syls.maxOf { it.endTimeMs }

            val slot = if (layoutMode == "One Row") {
                0
            } else if (idx == 0) {
                0
            } else {
                val gapFromPrevMs = firstStart - prevEndMs
                if (gapFromPrevMs >= longGapResetMs) {
                    0 // Reset to Row 1 after >= 10s gap
                } else {
                    1 - prevSlot
                }
            }

            rawLines.add(
                RawLine(
                    lineIndex = lineIdx,
                    syllables = syls,
                    rowSlot = slot,
                    firstStartMs = firstStart,
                    lastEndMs = lastEnd
                )
            )
            prevSlot = slot
            prevEndMs = lastEnd
        }

        if (rawLines.isEmpty()) return emptyList()

        val safeStepIn = stepInMs.coerceAtLeast(0L)
        val safeStepOut = stepOutMs.coerceAtLeast(0L)

        // Resolve appear/disappear windows per row slot so adjacent lines on the same row never overlap
        val appearTimes = LongArray(rawLines.size) { i ->
            rawLines[i].firstStartMs - safeStepIn
        }
        val disappearTimes = LongArray(rawLines.size) { i ->
            rawLines[i].lastEndMs + safeStepOut
        }

        for (slot in 0..1) {
            val indicesInSlot = rawLines.indices.filter { rawLines[it].rowSlot == slot }
            for (k in 0 until indicesInSlot.size - 1) {
                val currIdx = indicesInSlot[k]
                val nextIdx = indicesInSlot[k + 1]

                if (disappearTimes[currIdx] > appearTimes[nextIdx]) {
                    val gap = rawLines[nextIdx].firstStartMs - rawLines[currIdx].lastEndMs
                    if (gap <= 0L) {
                        disappearTimes[currIdx] = rawLines[currIdx].lastEndMs
                        appearTimes[nextIdx] = maxOf(rawLines[currIdx].lastEndMs, rawLines[nextIdx].firstStartMs)
                    } else {
                        val totalDesired = (safeStepOut + safeStepIn).coerceAtLeast(1L)
                        val allocatedOut = (gap * safeStepOut) / totalDesired
                        val boundary = rawLines[currIdx].lastEndMs + allocatedOut
                        disappearTimes[currIdx] = boundary
                        appearTimes[nextIdx] = boundary
                    }
                }
            }
        }

        return rawLines.mapIndexed { i, raw ->
            LineSchedule(
                lineIndex = raw.lineIndex,
                syllables = raw.syllables,
                rowSlot = raw.rowSlot,
                firstStartMs = raw.firstStartMs,
                lastEndMs = raw.lastEndMs,
                appearMs = appearTimes[i],
                disappearMs = disappearTimes[i]
            )
        }
    }

    fun computeLineAlpha(
        schedule: LineSchedule,
        effectiveTimeMs: Long,
        enableFadeEffect: Boolean,
        fadeInMs: Long,
        fadeOutMs: Long
    ): Float {
        if (effectiveTimeMs < schedule.appearMs || effectiveTimeMs > schedule.disappearMs) {
            return 0f
        }
        if (!enableFadeEffect) {
            return 1f
        }

        val stepInWindow = (schedule.firstStartMs - schedule.appearMs).coerceAtLeast(0L)
        val stepOutWindow = (schedule.disappearMs - schedule.lastEndMs).coerceAtLeast(0L)

        val effectiveFadeIn = fadeInMs.coerceIn(0L, stepInWindow)
        val effectiveFadeOut = fadeOutMs.coerceIn(0L, stepOutWindow)

        val inAlpha = if (effectiveFadeIn > 0L && effectiveTimeMs < schedule.appearMs + effectiveFadeIn) {
            val t = ((effectiveTimeMs - schedule.appearMs).toFloat() / effectiveFadeIn.toFloat()).coerceIn(0f, 1f)
            smoothstep(t)
        } else {
            1f
        }

        val fadeOutStartMs = schedule.disappearMs - effectiveFadeOut
        val outAlpha = if (effectiveFadeOut > 0L && effectiveTimeMs > fadeOutStartMs) {
            val t = ((schedule.disappearMs - effectiveTimeMs).toFloat() / effectiveFadeOut.toFloat()).coerceIn(0f, 1f)
            smoothstep(t)
        } else {
            1f
        }

        return minOf(inAlpha, outAlpha).coerceIn(0f, 1f)
    }

    fun resolveDisplayRows(
        schedules: List<LineSchedule>,
        effectiveTimeMs: Long,
        enableFadeEffect: Boolean,
        fadeInMs: Long,
        fadeOutMs: Long
    ): DisplayRowsState {
        if (schedules.isEmpty()) return DisplayRowsState()

        val row1 = pickRowDisplay(schedules, slot = 0, effectiveTimeMs, enableFadeEffect, fadeInMs, fadeOutMs)
        val row2 = pickRowDisplay(schedules, slot = 1, effectiveTimeMs, enableFadeEffect, fadeInMs, fadeOutMs)

        return DisplayRowsState(row1 = row1, row2 = row2)
    }

    private fun pickRowDisplay(
        schedules: List<LineSchedule>,
        slot: Int,
        effectiveTimeMs: Long,
        enableFadeEffect: Boolean,
        fadeInMs: Long,
        fadeOutMs: Long
    ): ActiveRowDisplay? {
        val candidates = schedules.filter {
            it.rowSlot == slot &&
                effectiveTimeMs >= it.appearMs &&
                effectiveTimeMs <= it.disappearMs
        }
        if (candidates.isEmpty()) return null

        // Prefer actively sung line if multiple somehow overlap
        val chosen = candidates.firstOrNull {
            effectiveTimeMs >= it.firstStartMs && effectiveTimeMs <= it.lastEndMs
        } ?: candidates.last()

        val alpha = computeLineAlpha(chosen, effectiveTimeMs, enableFadeEffect, fadeInMs, fadeOutMs)
        if (alpha <= 0.001f) return null

        return ActiveRowDisplay(
            lineIndex = chosen.lineIndex,
            syllables = chosen.syllables,
            firstStartMs = chosen.firstStartMs,
            lastEndMs = chosen.lastEndMs,
            alpha = alpha
        )
    }

    private fun smoothstep(t: Float): Float {
        val clamped = t.coerceIn(0f, 1f)
        return clamped * clamped * (3f - 2f * clamped)
    }
}
