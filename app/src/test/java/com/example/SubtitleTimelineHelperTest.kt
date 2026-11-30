package com.example

import com.example.data.TimedSyllable
import com.example.ui.util.SubtitleTimelineHelper
import org.junit.Assert.*
import org.junit.Test

class SubtitleTimelineHelperTest {

    private fun line(lineIdx: Int, startMs: Long, endMs: Long, text: String = "Line$lineIdx"): TimedSyllable {
        return TimedSyllable(
            lineIndex = lineIdx,
            syllableIndex = lineIdx * 10,
            text = text,
            startTimeMs = startMs,
            endTimeMs = endMs
        )
    }

    @Test
    fun normalAlternation_placesEvenAndOddLinesOnRows1And2() {
        val syllables = listOf(
            line(0, 1000L, 4000L),
            line(1, 4500L, 8000L),
            line(2, 8500L, 12000L),
            line(3, 12500L, 16000L)
        )

        val schedules = SubtitleTimelineHelper.buildLineSchedules(
            syncedSyllables = syllables,
            layoutMode = "Two Rows",
            stepInMs = 2000L,
            stepOutMs = 2000L
        )

        assertEquals(listOf(0, 1, 0, 1), schedules.map { it.rowSlot })
    }

    @Test
    fun longGapTenSecondsOrMore_resetsNextLineToRow1() {
        // Line 0 (Row 1) -> Line 1 (Row 2) -> Line 2 (Row 1, ends at 16000ms)
        // Line 3 starts at 26000ms (10,000ms gap) -> must reset to Row 1 (slot 0), NOT stay fixed on Row 2!
        // Line 4 starts at 30500ms (500ms gap) -> must alternate to Row 2 (slot 1)!
        val syllables = listOf(
            line(0, 1000L, 4000L),
            line(1, 4500L, 8000L),
            line(2, 12000L, 16000L),
            line(3, 26000L, 30000L),
            line(4, 30500L, 34000L)
        )

        val schedules = SubtitleTimelineHelper.buildLineSchedules(
            syncedSyllables = syllables,
            layoutMode = "Two Rows",
            stepInMs = 2000L,
            stepOutMs = 2000L
        )

        assertEquals(listOf(0, 1, 0, 0, 1), schedules.map { it.rowSlot })

        // Verify at t=24500ms (during stepIn of Line 3), Line 3 appears on Row 1 and Row 2 is empty
        val rowsBeforeLine3 = SubtitleTimelineHelper.resolveDisplayRows(
            schedules = schedules,
            effectiveTimeMs = 24500L,
            enableFadeEffect = true,
            fadeInMs = 500L,
            fadeOutMs = 1000L
        )
        assertNotNull(rowsBeforeLine3.row1)
        assertEquals(3, rowsBeforeLine3.row1!!.lineIndex)
        assertNull(rowsBeforeLine3.row2)
    }

    @Test
    fun longGapAfterRow1Line_alsoKeepsNextLineOnRow1ThenAlternates() {
        // Line 0 (Row 1, ends at 4000ms) -> 12s gap -> Line 1 starts at 16000ms -> Row 1 (slot 0)
        // Line 2 starts at 20500ms -> Row 2 (slot 1)
        val syllables = listOf(
            line(0, 1000L, 4000L),
            line(1, 16000L, 20000L),
            line(2, 20500L, 24000L)
        )

        val schedules = SubtitleTimelineHelper.buildLineSchedules(
            syncedSyllables = syllables,
            layoutMode = "Two Rows",
            stepInMs = 2000L,
            stepOutMs = 2000L
        )

        assertEquals(listOf(0, 0, 1), schedules.map { it.rowSlot })
    }

    @Test
    fun fadeInAndFadeOut_rampSmoothlyAroundSingingWindow() {
        val syllables = listOf(line(0, 10000L, 14000L))
        val schedules = SubtitleTimelineHelper.buildLineSchedules(
            syncedSyllables = syllables,
            layoutMode = "Two Rows",
            stepInMs = 2000L,  // appearMs = 8000
            stepOutMs = 2000L  // disappearMs = 16000
        )
        val sched = schedules.first()

        // At exact appearMs (8000): alpha = 0
        assertEquals(0f, SubtitleTimelineHelper.computeLineAlpha(sched, 8000L, true, 500L, 1000L), 0.001f)

        // Halfway through fadeIn (8250): alpha = 0.5
        assertEquals(0.5f, SubtitleTimelineHelper.computeLineAlpha(sched, 8250L, true, 500L, 1000L), 0.001f)

        // After fadeIn and throughout singing (8500..14000): alpha = 1.0
        assertEquals(1f, SubtitleTimelineHelper.computeLineAlpha(sched, 8500L, true, 500L, 1000L), 0.001f)
        assertEquals(1f, SubtitleTimelineHelper.computeLineAlpha(sched, 12000L, true, 500L, 1000L), 0.001f)
        assertEquals(1f, SubtitleTimelineHelper.computeLineAlpha(sched, 14000L, true, 500L, 1000L), 0.001f)

        // Hold right after sweep (15000): alpha = 1.0, then fades out from 15000..16000
        assertEquals(1f, SubtitleTimelineHelper.computeLineAlpha(sched, 15000L, true, 500L, 1000L), 0.001f)
        assertEquals(0.5f, SubtitleTimelineHelper.computeLineAlpha(sched, 15500L, true, 500L, 1000L), 0.001f)
        assertEquals(0f, SubtitleTimelineHelper.computeLineAlpha(sched, 16000L, true, 500L, 1000L), 0.001f)

        // When fade disabled, alpha stays 1.0 within window
        assertEquals(1f, SubtitleTimelineHelper.computeLineAlpha(sched, 8100L, false, 500L, 1000L), 0.001f)
        assertEquals(1f, SubtitleTimelineHelper.computeLineAlpha(sched, 15900L, false, 500L, 1000L), 0.001f)
    }

    @Test
    fun oneRowMode_assignsAllLinesToRow1() {
        val syllables = listOf(
            line(0, 1000L, 3000L),
            line(1, 3500L, 5500L),
            line(2, 6000L, 8000L)
        )
        val schedules = SubtitleTimelineHelper.buildLineSchedules(
            syncedSyllables = syllables,
            layoutMode = "One Row",
            stepInMs = 1500L,
            stepOutMs = 1500L
        )
        assertEquals(listOf(0, 0, 0), schedules.map { it.rowSlot })
        // Adjacent schedules on same row should never overlap
        assertTrue(schedules[0].disappearMs <= schedules[1].appearMs)
        assertTrue(schedules[1].disappearMs <= schedules[2].appearMs)
    }
}
