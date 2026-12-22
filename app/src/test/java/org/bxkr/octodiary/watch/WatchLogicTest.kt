package org.bxkr.octodiary.watch

import com.google.gson.Gson
import org.bxkr.octodiary.BellPreset
import org.bxkr.octodiary.Diary
import org.bxkr.octodiary.LocalNotesStore
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.parseLongDateOrNull
import org.bxkr.octodiary.ui.adaptive.isCapsuleInsideRoundWatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class WatchLogicTest {

    private val gson = Gson()

    @Test
    fun roundChordMath_fitsTopBottomCapsulesAndClampsSmallerWatches() {
        listOf(225f, 233f).forEach { diameter ->
            assertTrue(
                "Top capsule must fit inside ${diameter}dp watch",
                isCapsuleInsideRoundWatch(
                    watchDiameterDp = diameter,
                    capsuleWidthDp = WATCH_TOP_CAPSULE_MAX_WIDTH_DP,
                    capsuleHeightDp = WATCH_TOP_CAPSULE_HEIGHT_DP,
                    verticalMarginDp = WATCH_TOP_CAPSULE_MARGIN_DP
                )
            )
            assertTrue(
                "Bottom dock must fit inside ${diameter}dp watch",
                isCapsuleInsideRoundWatch(
                    watchDiameterDp = diameter,
                    capsuleWidthDp = WATCH_BOTTOM_DOCK_WIDTH_DP,
                    capsuleHeightDp = WATCH_BOTTOM_DOCK_HEIGHT_DP,
                    verticalMarginDp = WATCH_BOTTOM_DOCK_MARGIN_DP
                )
            )
            val maxTop = computeMaxCapsuleWidthInRoundWatch(
                watchDiameterDp = diameter,
                capsuleHeightDp = WATCH_TOP_CAPSULE_HEIGHT_DP,
                verticalMarginDp = WATCH_TOP_CAPSULE_MARGIN_DP,
                safetyMarginDp = 1.0f
            )
            assertTrue(maxTop >= WATCH_TOP_CAPSULE_MAX_WIDTH_DP)
        }

        // Smaller 192dp round watch gets a positive safely clamped width
        val narrowMax = computeMaxCapsuleWidthInRoundWatch(
            watchDiameterDp = 192f,
            capsuleHeightDp = WATCH_BOTTOM_DOCK_HEIGHT_DP,
            verticalMarginDp = WATCH_BOTTOM_DOCK_MARGIN_DP,
            safetyMarginDp = 1f
        )
        assertTrue(narrowMax in 80f..116f)
        assertTrue(
            isCapsuleInsideRoundWatch(
                watchDiameterDp = 192f,
                capsuleWidthDp = narrowMax,
                capsuleHeightDp = WATCH_BOTTOM_DOCK_HEIGHT_DP,
                verticalMarginDp = WATCH_BOTTOM_DOCK_MARGIN_DP
            )
        )

        // Invalid dimensions return 0
        assertEquals(0f, computeMaxCapsuleWidthInRoundWatch(0f, 24f, 9f), 0.001f)
        assertEquals(0f, computeMaxCapsuleWidthInRoundWatch(225f, 0f, 9f), 0.001f)

        // Horizontal inset decreases toward screen equator
        val insetNearTop = computeRoundSafeHorizontalInsetDp(225f, distanceFromEdgeDp = 34f)
        val insetCenter = computeRoundSafeHorizontalInsetDp(225f, distanceFromEdgeDp = 112.5f)
        assertTrue(insetNearTop > insetCenter)
        assertEquals(4f, insetCenter, 0.01f)
    }

    @Test
    fun radialQuickHub_fitsZeroClipAcrossAllRoundWatchSizes() {
        listOf(192f, 210f, 225f, 233f, 250f).forEach { diameter ->
            val sizing = resolveRadialHubSizing(diameter)
            val nodes = computeRadialHubNodes(sizing.orbitRadiusDp, sizing.centerOffsetYDp)
            assertEquals(6, nodes.size)
            assertTrue(
                "Radial hub must fit cleanly inside ${diameter}dp round screen",
                isRadialHubInsideRoundWatch(
                    watchDiameterDp = diameter,
                    orbitRadiusDp = sizing.orbitRadiusDp,
                    nodeDiameterDp = sizing.nodeDiameterDp,
                    centerOffsetYDp = sizing.centerOffsetYDp
                )
            )
        }

        // Oversized orbit or colliding buttons must be rejected
        assertFalse(
            isRadialHubInsideRoundWatch(
                watchDiameterDp = 225f,
                orbitRadiusDp = 105f,
                nodeDiameterDp = 44f
            )
        )
        assertFalse(
            isRadialHubInsideRoundWatch(
                watchDiameterDp = 225f,
                orbitRadiusDp = 45f,
                nodeDiameterDp = 44f
            )
        )
    }

    @Test
    fun chronograph_enforcesExclusiveEndBoundarySkipsCancelledAndSupportsBellOverride() {
        val tz = TimeZone.getTimeZone("UTC")
        val ev1 = gson.fromJson(
            """{"id":1,"subject_name":"Алгебра","room_number":"304","cancelled":false,"start_at":"2026-12-16T08:30:00Z","finish_at":"2026-12-16T09:15:00Z"}""",
            Event::class.java
        )
        val evCancelled = gson.fromJson(
            """{"id":2,"subject_name":"Отмененный","room_number":"101","cancelled":true,"start_at":"2026-12-16T09:20:00Z","finish_at":"2026-12-16T10:05:00Z"}""",
            Event::class.java
        )
        val ev2 = gson.fromJson(
            """{"id":3,"subject_name":"Физика","room_number":"210","cancelled":false,"start_at":"2026-12-16T09:30:00Z","finish_at":"2026-12-16T10:15:00Z"}""",
            Event::class.java
        )
        val list = listOf(ev1, evCancelled, ev2)
        val start1 = ev1.startAt.parseLongDateOrNull()!!.time
        val finish1 = ev1.finishAt.parseLongDateOrNull()!!.time

        // Mid first lesson: shows next room badge and countdown
        val inFirst = computeWristChronographState(start1 + 15 * 60_000L, list, timeZone = tz)
        assertEquals(WristChronographPhase.IN_LESSON, inFirst.phase)
        assertEquals("01/02", inFirst.lessonIndexLabel)
        assertEquals("210", inFirst.nextRoomBadge)
        assertEquals(45, inFirst.nextCountdownMin)
        assertEquals("09:15", inFirst.boundaryTimeLabel)
        assertFalse(inFirst.usingBellFallback)

        // Exact finish timestamp must transition to BREAK (half-open [start, finish))
        val exactEnd = computeWristChronographState(finish1, list, timeZone = tz)
        assertEquals(WristChronographPhase.BREAK, exactEnd.phase)
        assertEquals("Физика", exactEnd.primaryTitle)
        assertEquals("КАБ. 210", exactEnd.roomLabel)

        // Shortened 35m preset remaps Algebra onto 08:30-09:05 and Physics onto 09:15-09:50
        val shortenedBells = LocalNotesStore.presetBells(BellPreset.SHORTENED_35)
        val at0910 = start1 + 40 * 60_000L // 09:10 UTC -> break under 35m shortened day!
        val shortenedBreak = computeWristChronographState(
            nowMs = at0910,
            dayEvents = list,
            bellSlots = shortenedBells,
            overrideEventTimesWithBells = true,
            timeZone = tz
        )
        assertEquals(WristChronographPhase.BREAK, shortenedBreak.phase)
        assertEquals("Физика", shortenedBreak.primaryTitle)
        assertEquals("КАБ. 210", shortenedBreak.roomLabel)
        assertTrue(shortenedBreak.usingBellFallback)

        // Empty day events gracefully fall back to saved bell schedule
        val bellFallback = computeWristChronographState(
            nowMs = start1 + 10 * 60_000L, // 08:40 UTC
            dayEvents = emptyList(),
            bellSlots = LocalNotesStore.presetBells(BellPreset.STANDARD_830),
            overrideEventTimesWithBells = false,
            timeZone = tz
        )
        assertEquals(WristChronographPhase.IN_LESSON, bellFallback.phase)
        assertEquals("Урок 1", bellFallback.primaryTitle)
        assertTrue(bellFallback.usingBellFallback)
    }

    @Test
    fun chronograph_demoClockAmbientShiftAndCountdownUnitsWorkAccurately() {
        val tz = TimeZone.getTimeZone("UTC")
        val demoAnchor = Calendar.getInstance(tz).apply {
            set(2024, Calendar.MARCH, 12, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val wallNow = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 17, 10, 25, 30)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val resolved = resolveChronographNowMs(wallNow, isDemo = true, demoAnchorMs = demoAnchor, timeZone = tz)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = resolved }
        assertEquals(2024, cal.get(Calendar.YEAR))
        assertEquals(Calendar.MARCH, cal.get(Calendar.MONTH))
        assertEquals(12, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(10, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(25, cal.get(Calendar.MINUTE))
        assertEquals(30, cal.get(Calendar.SECOND))

        assertEquals(wallNow, resolveChronographNowMs(wallNow, isDemo = false, demoAnchorMs = demoAnchor, timeZone = tz))

        // Ambient pixel shift rotates across 4 distinct corners every 60s
        val shifts = (0..3).map { m -> computeAmbientPixelShiftDp(m * 60_000L) }.toSet()
        assertEquals(4, shifts.size)

        val (shortText, shortUnit) = formatChronographCountdownWithUnit(14 * 60L + 5L)
        assertEquals("14:05", shortText)
        assertEquals("ММ:СС", shortUnit)

        val (longText, longUnit) = formatChronographCountdownWithUnit(95 * 60L)
        assertEquals("01:35", longText)
        assertEquals("ЧЧ:ММ", longUnit)
    }

    @Test
    fun weightedGradeSimulator_supportsWeightsCustomThresholdsAndFractionalFallback() {
        // Two 4s (weight 1 each -> sum 8, weight 2, avg 4.00)
        val existing = listOf(4 to 1, 4 to 1)

        // With weight x2 and threshold 4.50: (8 + 5*2)/(2 + 2) = 18/4 = 4.50 -> exactly 1 five needed!
        val needX2 = simulateWeightedAverageWeighted(
            existingMarks = existing,
            hypotheticalWeightedMarks = emptyList(),
            fiveThreshold = 4.50,
            fourThreshold = 3.50,
            neededMarkWeight = 2
        )
        assertEquals(1, needX2.neededFivesForTarget)
        assertEquals(4.50, needX2.nextTarget, 0.001)

        // Adding one 5x2 hits 4.50 exactly
        val afterX2 = simulateWeightedAverageWeighted(
            existingMarks = existing,
            hypotheticalWeightedMarks = listOf(5 to 2),
            fiveThreshold = 4.50,
            fourThreshold = 3.50,
            neededMarkWeight = 2
        )
        assertEquals(4.50, afterX2.projectedAvg, 0.001)
        assertEquals(0, afterX2.neededFivesForTarget)

        // Higher threshold 4.65 requires more fives at weight x1: (8 + 5n)/(2 + n) >= 4.65 => 0.35n >= 1.30 => n = 4
        val highThreshold = simulateWeightedAverageWeighted(
            existingMarks = existing,
            hypotheticalWeightedMarks = emptyList(),
            fiveThreshold = 4.65,
            fourThreshold = 3.65,
            neededMarkWeight = 1
        )
        assertEquals(4, highThreshold.neededFivesForTarget)

        // Fractional fallbackAverage must NOT truncate 4.60 -> 4
        val fallbackOnly = simulateWeightedAverageWeighted(
            existingMarks = emptyList(),
            hypotheticalWeightedMarks = emptyList(),
            fiveThreshold = 4.65,
            fourThreshold = 3.65,
            fallbackAverage = 4.60
        )
        assertEquals(4.60, fallbackOnly.currentAvg, 0.001)
        assertEquals(4.60, fallbackOnly.projectedAvg, 0.001)
        assertEquals(1, fallbackOnly.neededFivesForTarget)
    }

    @Test
    fun pairingParserAndHostPortValidator_handleSpacesUrlsPortsAndLanBounds() {
        val jwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIiwiaXNzIjoiaHR0cHM6Ly9hdXRoZWR1Lm1vc3JlZy5ydSJ9.signaturepart12345"

        // Spaced PIN copied from watch display ("4 8 2 1") must match "4821"
        val spacedPin = parsePairingSubmission(
            pinInput = "4 8 2 1",
            expectedPin = "4821",
            diaryParam = "myschool",
            secretInput = jwt
        )
        assertTrue(spacedPin is WatchPairingSubmission.DirectToken)
        assertEquals(Diary.MySchool, (spacedPin as WatchPairingSubmission.DirectToken).diary)

        // Host & port parser
        assertEquals("192.168.0.74" to 8788, parseWatchHostAndPort("192.168.0.74"))
        assertEquals("192.168.0.74" to 8788, parseWatchHostAndPort("http://192.168.0.74:8788/"))
        assertEquals("10.0.0.15" to 43219, parseWatchHostAndPort("http://10.0.0.15:43219/pair"))
        assertNotNull(parseWatchHostAndPort("172.16.4.9:8788"))

        // Reject public IPs, loopback, invalid ports, and blanks
        assertNull(parseWatchHostAndPort("8.8.8.8:8788"))
        assertNull(parseWatchHostAndPort("127.0.0.1:8788"))
        assertNull(parseWatchHostAndPort("192.168.0.74:0"))
        assertNull(parseWatchHostAndPort("192.168.0.74:99999"))
        assertNull(parseWatchHostAndPort("   "))
    }
}
