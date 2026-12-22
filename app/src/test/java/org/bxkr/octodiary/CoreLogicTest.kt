package org.bxkr.octodiary

import org.bxkr.octodiary.models.localevents.LocalEventsStore
import org.bxkr.octodiary.models.localevents.PersonalEvent
import org.bxkr.octodiary.models.marklistdate.Mark
import org.bxkr.octodiary.screens.navsections.daybook.computeBreakInfo
import org.bxkr.octodiary.screens.navsections.daybook.computeDropletLayout
import org.bxkr.octodiary.screens.navsections.daybook.computeLessonProgress
import org.bxkr.octodiary.screens.navsections.daybook.formatRemainingBreakShort
import org.bxkr.octodiary.screens.navsections.homeworks.ComplexityTier
import org.bxkr.octodiary.screens.navsections.homeworks.analyzeHomeworkComplexity
import org.bxkr.octodiary.screens.navsections.homeworks.computeStarConstellation
import org.bxkr.octodiary.screens.navsections.marks.buildSolarSystemClusters
import org.bxkr.octodiary.screens.navsections.marks.calculateMarkAverage
import org.bxkr.octodiary.screens.navsections.marks.parseMarksInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class CoreLogicTest {

    @Test
    fun decodeJwtPayloadMap_handlesNestedObjectsAndPadding() {
        val payloadJson = """{"sub":"123","exp":4102444800,"roles":["student"],"meta":{"school":"МБОУ"}}"""
        val segment = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(payloadJson.toByteArray(Charsets.UTF_8))

        val map = decodeJwtPayloadMap(segment)
        assertNotNull(map)
        assertEquals("123", map!!["sub"])
        assertEquals(4102444800L, (map["exp"] as Number).toLong())
        assertTrue(map["roles"] is String)
        assertTrue(map["meta"] is String)
    }

    @Test
    fun isJwtExpired_checksFutureAndPastTokens() {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val header = encoder.encodeToString("""{"alg":"none"}""".toByteArray())
        val pastPayload = encoder.encodeToString("""{"exp":946684800}""".toByteArray())
        val futurePayload = encoder.encodeToString("""{"exp":4102444800}""".toByteArray())

        assertEquals(true, "$header.$pastPayload.sig".isJwtExpired())
        assertEquals(false, "$header.$futurePayload.sig".isJwtExpired())
        assertNull("malformed_token".isJwtExpired())
    }

    @Test
    fun dateParsersAndRangeChecks_workSafelyWithoutExceptions() {
        val day = "2026-09-14".parseFromDayOrNull()
        assertNotNull(day)
        assertNull("not-a-date".parseFromDayOrNull())

        val iso = "2026-09-14T15:30:00+03:00".parseLongDateOrNull()
        assertNotNull(iso)
        assertNull("garbage".parseLongDateOrNull())

        val startDay = "2026-09-14".parseFromDayOrNull()!!.time
        val endDay = "2026-09-16".parseFromDayOrNull()!!.time
        val insideSameEndDayEvening = "2026-09-16T22:15:00+03:00".parseLongDateOrNull()!!
        val outsideAfter = "2026-09-17T08:00:00+03:00".parseLongDateOrNull()!!

        assertTrue(insideSameEndDayEvening.isDateBetween(listOf(startDay, endDay)))
        assertFalse(outsideAfter.isDateBetween(listOf(startDay, endDay)))
        assertFalse(insideSameEndDayEvening.isDateBetween(listOf(startDay)))
    }

    @Test
    fun fullName_omitsNullAndBlankMiddleNames() {
        assertEquals("Иванов Иван", fullName("Иванов", "Иван", null))
        assertEquals("Иванов Иван", fullName("Иванов", "Иван", "  "))
        assertEquals("Иванов Иван Иванович", fullName("Иванов", "Иван", "Иванович"))
    }

    @Test
    fun markCalculator_parsesWeightedMarksAndComputesAverage() {
        val marks = parseMarksInput("5^2 4 invalid 3^1 200")
        assertEquals(3, marks.size)
        assertEquals("5", marks[0].value)
        assertEquals(2, marks[0].weight)
        assertEquals(4.25, calculateMarkAverage(marks)!!, 0.001)
        assertNull(calculateMarkAverage(emptyList()))
    }

    @Test
    fun localEventsStore_roundTripsAndConvertsToScheduleEvent() {
        val event = PersonalEvent(
            id = "evt-1",
            title = "Олимпиада",
            date = "2026-10-12",
            startTime = "10:00",
            endTime = "12:00",
            place = "Каб. 305",
            description = "Взять калькулятор"
        )
        val json = LocalEventsStore.toJson(listOf(event))
        val parsed = LocalEventsStore.parseList(json)
        assertEquals(1, parsed.size)
        assertEquals("Олимпиада", parsed[0].title)
        assertEquals("2026-10-12T10:00:00+03:00", parsed[0].toScheduleEvent().startAt)
        assertEquals("EVENTS", parsed[0].toScheduleEvent().source)
        assertTrue(LocalEventsStore.parseList("broken-json").isEmpty())
    }

    @Test
    fun dropletEngine_computesProgressBreakAndBoundedNodes() {
        val nodes = computeDropletLayout(count = 6, seed = 42L)
        assertEquals(6, nodes.size)
        assertTrue(nodes.all { it.normalizedX in 0.22f..0.78f })

        assertEquals(0f, computeLessonProgress(1000L, 2000L, 500L), 0.0001f)
        assertEquals(0.5f, computeLessonProgress(1000L, 2000L, 1500L), 0.0001f)
        assertEquals(1f, computeLessonProgress(1000L, 2000L, 2500L), 0.0001f)

        val brk = computeBreakInfo(
            prevFinishMillis = 600_000L,
            nextStartMillis = 1_500_000L,
            nowMillis = 900_000L
        )
        assertNotNull(brk)
        assertEquals(15, brk!!.durationMinutes)
        assertTrue(brk.isActive)
        assertEquals(600L, brk.remainingSeconds)
        assertEquals("10м 0с", formatRemainingBreakShort(brk.remainingSeconds))
    }

    @Test
    fun homeworkComplexity_detectsNumericAndLengthDifficulty() {
        val easy = analyzeHomeworkComplexity(text = "Стр. 12", materialsCount = 0)
        assertEquals(ComplexityTier.Easy, easy.tier)
        assertEquals(1, easy.numberCount)

        val numbersHeavy = analyzeHomeworkComplexity(
            text = "Решить номера 231 233 4665 5656 565 343 из учебника",
            materialsCount = 1
        )
        assertTrue(numbersHeavy.numberCount == 6)
        assertTrue(numbersHeavy.tier == ComplexityTier.Hard || numbersHeavy.tier == ComplexityTier.Cosmic)

        val essayCosmic = analyzeHomeworkComplexity(
            text = "Написать большое сочинение и подготовить презентацию по главам 10-15, разобрать упражнения 231 233 4665 5656 565 343 и оформить конспект в тетради.",
            materialsCount = 2
        )
        assertEquals(ComplexityTier.Cosmic, essayCosmic.tier)
    }

    @Test
    fun starConstellation_placesStarsWithinBounds() {
        val stars = computeStarConstellation(count = 7, seed = 101L)
        assertEquals(7, stars.size)
        assertTrue(stars.all { it.normalizedX in 0.22f..0.78f })
    }

    @Test
    fun solarSystemClusters_mergesMultipleMarksPerSubjectOntoOnePlanet() {
        val marks = listOf(
            sampleMark(id = 1L, subjectId = 10L, subjectName = "Алгебра", value = "5", updated = "2026-09-14T10:00:00"),
            sampleMark(id = 2L, subjectId = 10L, subjectName = "Алгебра", value = "4", updated = "2026-09-15T11:00:00"),
            sampleMark(id = 3L, subjectId = 20L, subjectName = "Физика", value = "5", updated = "2026-09-14T09:00:00"),
        )
        val clusters = buildSolarSystemClusters(marks, seed = 999L)
        assertEquals(2, clusters.size)
        val algebra = clusters.first { it.subjectId == 10L }
        val physics = clusters.first { it.subjectId == 20L }
        assertEquals(2, algebra.marks.size)
        assertEquals(1, physics.marks.size)
        assertTrue(algebra.planet != physics.planet)
    }

    @Test
    fun versionComparator_detectsNewerReleasesAccurately() {
        assertTrue(org.bxkr.octodiary.updater.VersionComparator.isNewer("v3.1.1", "3.1.0"))
        assertTrue(org.bxkr.octodiary.updater.VersionComparator.isNewer("v4.0.0", "3.9.9"))
        assertFalse(org.bxkr.octodiary.updater.VersionComparator.isNewer("v3.1.0", "3.1.0"))
        assertFalse(org.bxkr.octodiary.updater.VersionComparator.isNewer("v3.0.9", "3.1.0"))
        assertFalse(org.bxkr.octodiary.updater.VersionComparator.isNewer("invalid", "3.1.0"))
    }

    @Test
    fun jwtValidation_rejectsNonJwtRefreshResponses() {
        val header = "eyJhbGciOiJub25lIn0"
        val payload = "eyJzdWIiOiIxMjM0NTY3ODkwMTIzNDU2Nzg5MCIsImV4cCI6NDEwMjQ0NDgwMH0"
        val validJwt = "$header.$payload.sig_part_12345"

        assertTrue(isLikelyJwt(validJwt))
        assertFalse(isLikelyJwt("<html>502 Bad Gateway</html>"))
        assertFalse(isLikelyJwt("short.tok.en"))
        assertEquals(validJwt, DataService.parseRefreshedToken("""{"token":"$validJwt"}"""))
        assertNull(DataService.parseRefreshedToken("""{"error":"unauthorized"}"""))
    }

    @Test
    fun updaterJsonParser_extractsApkReleaseInfo() {
        val sampleJson = """
            {
              "tag_name": "v8.1.0",
              "name": "MySchool Clean 8.1.0",
              "body": "Добавлена версия для часов Wear OS",
              "html_url": "https://github.com/blinoed-UWU/myschool-clean/releases/tag/v8.1.0",
              "assets": [
                {
                  "name": "myschool-clean-watch-8.1.0.apk",
                  "size": 5242880,
                  "browser_download_url": "https://github.com/blinoed-UWU/myschool-clean/releases/download/v8.1.0/myschool-clean-watch-8.1.0.apk"
                },
                {
                  "name": "myschool-clean-8.1.0.apk",
                  "size": 10485760,
                  "browser_download_url": "https://github.com/blinoed-UWU/myschool-clean/releases/download/v8.1.0/myschool-clean-8.1.0.apk"
                }
              ]
            }
        """.trimIndent()
        val parsed = org.bxkr.octodiary.updater.AppUpdater.parseReleaseJson(sampleJson)
        assertNotNull(parsed)
        assertEquals("8.1.0", parsed!!.versionName)
        assertEquals(10485760L, parsed.apkSizeBytes)
        assertTrue(parsed.apkDownloadUrl.endsWith("myschool-clean-8.1.0.apk"))
    }

    @Test
    fun watchAdaptiveMetrics_detectsXiaomiWatch2RoundScreenAndSafeDockGeometry() {
        val watch = org.bxkr.octodiary.ui.adaptive.resolveAdaptiveMetrics(
            widthDp = 225,
            heightDp = 225,
            isLowRam = false,
            cpuCores = 4,
            profile = PerformanceProfile.AUTO,
            isScreenRound = true,
            isWatchDevice = true
        )
        assertEquals(org.bxkr.octodiary.ui.adaptive.ScreenSizeTier.WATCH_ROUND, watch.tier)
        assertTrue(watch.isWatch)
        assertTrue(watch.isRound)
        assertEquals(PerformanceProfile.BALANCED, watch.effectiveTier)
        assertTrue(
            org.bxkr.octodiary.ui.adaptive.isCapsuleInsideRoundWatch(
                watchDiameterDp = 225f,
                capsuleWidthDp = org.bxkr.octodiary.watch.WATCH_BOTTOM_DOCK_WIDTH_DP,
                capsuleHeightDp = org.bxkr.octodiary.watch.WATCH_BOTTOM_DOCK_HEIGHT_DP,
                verticalMarginDp = org.bxkr.octodiary.watch.WATCH_BOTTOM_DOCK_MARGIN_DP
            )
        )
        assertTrue(
            org.bxkr.octodiary.ui.adaptive.isCapsuleInsideRoundWatch(
                watchDiameterDp = 225f,
                capsuleWidthDp = org.bxkr.octodiary.watch.WATCH_TOP_CAPSULE_MAX_WIDTH_DP,
                capsuleHeightDp = org.bxkr.octodiary.watch.WATCH_TOP_CAPSULE_HEIGHT_DP,
                verticalMarginDp = org.bxkr.octodiary.watch.WATCH_TOP_CAPSULE_MARGIN_DP
            )
        )
    }

    @Test
    fun watchPairingServer_validatesPinDirectJwtAndCallbackUrl() {
        val jwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIiwiaXNzIjoiaHR0cHM6Ly9hdXRoZWR1Lm1vc3JlZy5ydSJ9.signaturepart12345"

        val badPin = org.bxkr.octodiary.watch.parsePairingSubmission(
            pinInput = "9999",
            expectedPin = "4821",
            diaryParam = "myschool",
            secretInput = jwt
        )
        assertTrue(badPin is org.bxkr.octodiary.watch.WatchPairingSubmission.Invalid)

        val okJwt = org.bxkr.octodiary.watch.parsePairingSubmission(
            pinInput = "4821",
            expectedPin = "4821",
            diaryParam = "mes",
            secretInput = "Bearer $jwt"
        )
        assertTrue(okJwt is org.bxkr.octodiary.watch.WatchPairingSubmission.DirectToken)
        okJwt as org.bxkr.octodiary.watch.WatchPairingSubmission.DirectToken
        assertEquals(jwt, okJwt.token)
        assertEquals(Diary.MES, okJwt.diary)

        val okCode = org.bxkr.octodiary.watch.parsePairingSubmission(
            pinInput = "4821",
            expectedPin = "4821",
            diaryParam = "myschool",
            secretInput = "dnevnik-mes://authRegionRedirect?code=abc123xyz&state=guid-777"
        )
        assertTrue(okCode is org.bxkr.octodiary.watch.WatchPairingSubmission.AuthCode)
        okCode as org.bxkr.octodiary.watch.WatchPairingSubmission.AuthCode
        assertEquals("abc123xyz", okCode.code)
        assertEquals("guid-777", okCode.state)
        assertEquals(Diary.MySchool, okCode.diary)

        assertTrue(org.bxkr.octodiary.watch.isPrivateLanIpv4("192.168.0.74"))
        assertTrue(org.bxkr.octodiary.watch.isPrivateLanIpv4("10.0.0.5"))
        assertTrue(org.bxkr.octodiary.watch.isPrivateLanIpv4("172.16.1.20"))
        assertFalse(org.bxkr.octodiary.watch.isPrivateLanIpv4("8.8.8.8"))
        assertFalse(org.bxkr.octodiary.watch.isPrivateLanIpv4("127.0.0.1"))
    }

    @Test
    fun networkService_fallbackDnsPreservesHostnameForTlsSni() {
        val mosreg = org.bxkr.octodiary.network.NetworkService.fallbackAddressesForHost("myschool.mosreg.ru")
        assertTrue(mosreg.size >= 2)
        assertEquals("myschool.mosreg.ru", mosreg.first().hostName)
        assertEquals("212.11.155.165", mosreg.first().hostAddress)

        val mos = org.bxkr.octodiary.network.NetworkService.fallbackAddressesForHost("school.mos.ru")
        assertTrue(mos.size >= 2)
        assertEquals("school.mos.ru", mos.first().hostName)
        assertTrue(org.bxkr.octodiary.network.NetworkService.fallbackAddressesForHost("example.com").isEmpty())
    }

    @Test
    fun watchLessonChronograph_computesInLessonBreakAndAfterSchoolPhases() {
        val gson = com.google.gson.Gson()
        val ev1 = gson.fromJson(
            """{"id":1,"subject_name":"Алгебра","room_number":"304","start_at":"2026-12-16T08:30:00","finish_at":"2026-12-16T09:15:00"}""",
            org.bxkr.octodiary.models.events.Event::class.java
        )
        val ev2 = gson.fromJson(
            """{"id":2,"subject_name":"Физика","room_number":"210","start_at":"2026-12-16T09:30:00","finish_at":"2026-12-16T10:15:00"}""",
            org.bxkr.octodiary.models.events.Event::class.java
        )
        val list = listOf(ev1, ev2)
        val start1 = ev1.startAt.parseLongDateOrNull()!!.time
        val finish1 = ev1.finishAt.parseLongDateOrNull()!!.time
        val finish2 = ev2.finishAt.parseLongDateOrNull()!!.time

        val midLesson = org.bxkr.octodiary.watch.computeWristChronographState(start1 + 15 * 60_000L, list)
        assertEquals(org.bxkr.octodiary.watch.WristChronographPhase.IN_LESSON, midLesson.phase)
        assertEquals("Алгебра", midLesson.primaryTitle)
        assertEquals("КАБ. 304", midLesson.roomLabel)
        assertEquals("01/02", midLesson.lessonIndexLabel)
        assertTrue(midLesson.progress in 0.30f..0.36f)

        val midBreak = org.bxkr.octodiary.watch.computeWristChronographState(finish1 + 5 * 60_000L, list)
        assertEquals(org.bxkr.octodiary.watch.WristChronographPhase.BREAK, midBreak.phase)
        assertEquals("Физика", midBreak.primaryTitle)
        assertEquals("КАБ. 210", midBreak.roomLabel)

        val afterAll = org.bxkr.octodiary.watch.computeWristChronographState(finish2 + 10 * 60_000L, list)
        assertEquals(org.bxkr.octodiary.watch.WristChronographPhase.AFTER_SCHOOL, afterAll.phase)
    }

    @Test
    fun watchGradeSimulator_computesWeightedProjectionAndNeededFives() {
        val existing = listOf(4 to 2, 5 to 1) // sum=13, weight=3 => 4.333...
        val base = org.bxkr.octodiary.watch.simulateWeightedAverage(existing, emptyList())
        assertEquals(13.0 / 3.0, base.currentAvg, 0.001)
        assertEquals(4.5, base.nextTarget, 0.001)
        assertEquals(1, base.neededFivesForTarget) // (13+5)/4 = 4.50

        val plusFive = org.bxkr.octodiary.watch.simulateWeightedAverage(existing, listOf(5))
        assertEquals(4.5, plusFive.projectedAvg, 0.001)
        assertEquals(0, plusFive.neededFivesForTarget)
        assertTrue(plusFive.delta > 0.16)
    }

    @Test
    fun computeWeekDays_returnsSevenConsecutiveDaysAcrossMonthBoundary() {
        val anchor = "2026-09-30".parseFromDayOrNull()!!
        val monWeek = org.bxkr.octodiary.screens.navsections.daybook.computeWeekDays(anchor, weekStartsAlwaysMonday = true)
        assertEquals(7, monWeek.size)
        assertEquals("2026-09-28", monWeek.first().formatToDay())
        assertEquals("2026-10-04", monWeek.last().formatToDay())

        val sunWeek = org.bxkr.octodiary.screens.navsections.daybook.computeWeekDays(anchor, weekStartsAlwaysMonday = false)
        assertEquals(7, sunWeek.size)
    }

    @Test
    fun hoseWaterPosition_interpolatesChronologically() {
        val dummyEvent = com.google.gson.Gson().fromJson("{}", org.bxkr.octodiary.models.events.Event::class.java)
        val bulges = listOf(
            org.bxkr.octodiary.screens.navsections.daybook.HoseBulge(
                event = dummyEvent, lessonIndex = 1, centerX = 200f,
                topY = 100f, bottomY = 200f, halfWidth = 120f,
                startMs = 1000L, finishMs = 2000L
            )
        )
        assertEquals(100f, org.bxkr.octodiary.screens.navsections.daybook.computeHoseWaterPositionY(bulges, emptyList(), 500L)!!, 0.01f)
        assertEquals(150f, org.bxkr.octodiary.screens.navsections.daybook.computeHoseWaterPositionY(bulges, emptyList(), 1500L)!!, 0.01f)
        assertEquals(200f, org.bxkr.octodiary.screens.navsections.daybook.computeHoseWaterPositionY(bulges, emptyList(), 2500L)!!, 0.01f)
    }

    @Test
    fun computeRealTimePlanetAngles_returnsEightMonotonicDistinctAngles() {
        val planets0 = org.bxkr.octodiary.screens.navsections.marks.computeRealTimePlanetAngles(1_700_000_000_000L)
        val planetsLater = org.bxkr.octodiary.screens.navsections.marks.computeRealTimePlanetAngles(1_700_000_000_000L + 86_400_000L * 30L)
        assertEquals(8, planets0.size)
        assertEquals(8, planetsLater.size)
        val mercury0 = planets0[org.bxkr.octodiary.screens.navsections.marks.SolarPlanet.Mercury]!!
        val mercuryLater = planetsLater[org.bxkr.octodiary.screens.navsections.marks.SolarPlanet.Mercury]!!
        assertTrue(mercury0 in 0.0..360.0)
        assertTrue(mercury0 != mercuryLater)
    }

    @Test
    fun filterTodayMarks_keepsOnlyStrictlyTodayMarks() {
        val today = "2026-09-14".parseFromDayOrNull()!!
        val mTodayLesson = sampleMark(1L, 10L, "Алгебра", "5", "2026-09-14T10:00:00Z")
        val mYesterday = sampleMark(2L, 10L, "Алгебра", "4", "2026-09-13T10:00:00Z").copy(
            lessonDate = "2026-09-13",
            createdAt = "2026-09-13T10:00:00Z"
        )
        val filtered = org.bxkr.octodiary.screens.navsections.marks.filterTodayMarks(
            listOf(mTodayLesson, mYesterday),
            todayDate = today
        )
        assertEquals(1, filtered.size)
        assertEquals(1L, filtered.first().id)
    }

    @Test
    fun offsetDateByDays_shiftsWeekCorrectly() {
        val anchor = "2026-09-14".parseFromDayOrNull()!!
        val nextWeek = org.bxkr.octodiary.screens.navsections.daybook.offsetDateByDays(anchor, 7)
        val prevWeek = org.bxkr.octodiary.screens.navsections.daybook.offsetDateByDays(anchor, -7)
        assertEquals("2026-09-21", nextWeek.formatToDay())
        assertEquals("2026-09-07", prevWeek.formatToDay())
    }

    @Test
    fun computeMarksNeededForTarget_calculatesExactCountAndHandlesEdgeCases() {
        val marks = listOf(
            simpleMark(4, weight = 1),
            simpleMark(4, weight = 1),
        )
        // Average is 4.0; adding two 5s gives (8 + 10)/4 = 4.5
        assertEquals(2, org.bxkr.octodiary.screens.navsections.marks.computeMarksNeededForTarget(marks, 4.5, 5))
        // Already at or above 4.0 -> 0 needed
        assertEquals(0, org.bxkr.octodiary.screens.navsections.marks.computeMarksNeededForTarget(marks, 4.0, 5))
        // Cannot reach 4.5 by adding 4s
        assertNull(org.bxkr.octodiary.screens.navsections.marks.computeMarksNeededForTarget(marks, 4.5, 4))
        // Empty marks -> null
        assertNull(org.bxkr.octodiary.screens.navsections.marks.computeMarksNeededForTarget(emptyList(), 4.5, 5))
    }

    @Test
    fun nullableDateParsersAndTokenSanitizer_handleNullBlankAndDirtyInput() {
        val nullStr: String? = null
        assertNull(nullStr.parseFromDayOrNull())
        assertNull("   ".parseLongDateOrNull())
        assertEquals(0L, nullStr.parseLongDate().time)
        assertEquals("abc.def.ghi", sanitizeHttpHeaderToken("  abc\r\n.def.ghi  "))
        assertEquals("", sanitizeHttpHeaderToken("  \n\t  "))
    }

    @Test
    fun rubberPullAndBlackHoleAndFeatureConfig_behaveAccurately() {
        // Zero delta -> zero pull
        assertEquals(0f, org.bxkr.octodiary.ui.cosmic.computeRubberPull(0f, 30f, 1.5f), 0.001f)
        // Heavy Sun (high resistance, low max) pulls less than Star (low resistance, high max)
        val sunPull = org.bxkr.octodiary.ui.cosmic.computeRubberPull(100f, 16f, 3.8f)
        val starPull = org.bxkr.octodiary.ui.cosmic.computeRubberPull(100f, 44f, 0.85f)
        assertTrue(sunPull < starPull && sunPull > 0f && starPull <= 44f)

        // Black hole well pulls nearby star closer to well center, leaves distant star untouched
        val (nx, ny) = org.bxkr.octodiary.ui.cosmic.computeBlackHoleDisplacedPoint(100f, 100f, 200f, 100f, 250f, 1f)
        assertTrue(nx > 100f && nx < 200f)
        assertTrue(ny != 100f)
        val (farX, farY) = org.bxkr.octodiary.ui.cosmic.computeBlackHoleDisplacedPoint(0f, 0f, 500f, 500f, 200f, 1f)
        assertEquals(0f, farX, 0.001f)
        assertEquals(0f, farY, 0.001f)

        // FeatureConfig keeps Daybook & Profile always visible while toggling optional tabs
        val custom = FeatureConfig(showTabHomeworks = false, showTabDashboard = false, showTabMarks = true)
        assertEquals(listOf(NavSection.Daybook, NavSection.Marks, NavSection.Profile), custom.visibleNavSections())
    }

    @Test
    fun onboardingGuideTriggerMatchesLoginLoadedAndCompletionState() {
        assertTrue(org.bxkr.octodiary.components.shouldShowOnboardingGuide(isLoggedIn = true, isLoaded = true, alreadyCompleted = false))
        assertFalse(org.bxkr.octodiary.components.shouldShowOnboardingGuide(isLoggedIn = false, isLoaded = true, alreadyCompleted = false))
        assertFalse(org.bxkr.octodiary.components.shouldShowOnboardingGuide(isLoggedIn = true, isLoaded = false, alreadyCompleted = false))
        assertFalse(org.bxkr.octodiary.components.shouldShowOnboardingGuide(isLoggedIn = true, isLoaded = true, alreadyCompleted = true))
    }

    @Test
    fun solar3DProjection_rotatesStarsAndDepthSortsPlanets() {
        val p0 = org.bxkr.octodiary.screens.navsections.marks.projectPoint3D(100f, 0f, 0f, yawDeg = 0f, pitchDeg = 30f, cx = 500f, cy = 500f, baseScale = 300f)
        val p90 = org.bxkr.octodiary.screens.navsections.marks.projectPoint3D(100f, 0f, 0f, yawDeg = 90f, pitchDeg = 30f, cx = 500f, cy = 500f, baseScale = 300f)
        assertTrue(p0.x != p90.x || p0.z != p90.z)

        val starA = org.bxkr.octodiary.screens.navsections.marks.projectStarSphere3D(0.3f, 0.2f, 0.9f, yawDeg = 0f, pitchDeg = 20f, width = 1080f, height = 1920f)
        val starB = org.bxkr.octodiary.screens.navsections.marks.projectStarSphere3D(0.3f, 0.2f, 0.9f, yawDeg = 45f, pitchDeg = 20f, width = 1080f, height = 1920f)
        assertNotNull(starA)
        assertNotNull(starB)
        assertTrue(starA!!.x != starB!!.x)
    }

    @Test
    fun shakeChaos_accumulatesToFiveSecondsAndDecaysAtRest() {
        var acc = 0f
        repeat(50) {
            acc = org.bxkr.octodiary.ui.cosmic.updateShakeAccumulation(acc, accelMagnitudeG = 2.2f, dtSeconds = 0.1f)
        }
        assertEquals(5.0f, acc, 0.001f)

        val decayed = org.bxkr.octodiary.ui.cosmic.updateShakeAccumulation(acc, accelMagnitudeG = 1.0f, dtSeconds = 0.2f)
        assertTrue(decayed < 5.0f && decayed > 4.5f)
    }

    @Test
    fun ripplePush_pushesOutwardAtWaveFrontAndZeroWhenFaded() {
        val (px, py) = org.bxkr.octodiary.ui.cosmic.computeRipplePushVector(
            originX = 100f, originY = 100f,
            targetX = 200f, targetY = 100f,
            waveRadiusPx = 100f, waveFade = 1.0f
        )
        assertTrue(px > 10f && kotlin.math.abs(py) < 0.01f)

        val (fx, fy) = org.bxkr.octodiary.ui.cosmic.computeRipplePushVector(
            originX = 100f, originY = 100f,
            targetX = 200f, targetY = 100f,
            waveRadiusPx = 100f, waveFade = 0f
        )
        assertEquals(0f, fx, 0.001f)
        assertEquals(0f, fy, 0.001f)
    }

    @Test
    fun normalizeDrawnPolygon_normalizesBoundsAndRejectsTooFewPoints() {
        assertTrue(normalizeDrawnPolygon(listOf(NormalizedPoint(0.1f, 0.1f), NormalizedPoint(0.9f, 0.9f))).isEmpty())
        val poly = normalizeDrawnPolygon(
            listOf(
                NormalizedPoint(0.2f, 0.2f),
                NormalizedPoint(0.8f, 0.2f),
                NormalizedPoint(0.5f, 0.8f),
            )
        )
        assertEquals(3, poly.size)
        assertTrue(poly.all { it.x in 0.02f..0.98f && it.y in 0.02f..0.98f })
    }

    @Test
    fun bubbleLayout_handlesTinyDimensionsWithoutCrashingAndScatters() {
        val dummyEvent = com.google.gson.Gson().fromJson("{\"id\":1}", org.bxkr.octodiary.models.events.Event::class.java)
        val tiny = org.bxkr.octodiary.screens.navsections.daybook.computeConnectedBubbleNodes(
            events = listOf(dummyEvent, dummyEvent),
            dayKey = "2026-12-07",
            widthPx = 1f,
            heightPx = 1f,
            focusIndex = 0,
            densityScale = 3f
        )
        assertTrue(tiny.isEmpty())

        val events = (1..6).map { i ->
            com.google.gson.Gson().fromJson("{\"id\":$i}", org.bxkr.octodiary.models.events.Event::class.java)
        }
        val nodes = org.bxkr.octodiary.screens.navsections.daybook.computeConnectedBubbleNodes(
            events = events,
            dayKey = "2026-12-08",
            widthPx = 1080f,
            heightPx = 1500f,
            focusIndex = 1,
            densityScale = 2.5f
        )
        assertEquals(6, nodes.size)
        assertEquals(5f, org.bxkr.octodiary.screens.navsections.daybook.safeCoerce(10f, 10f, 0f), 0.01f)
    }

    @Test
    fun classifyDay_detectsWeekendHolidayAndSchoolDay() {
        val sat = "2026-12-12".parseFromDayOrNull()!!
        val mon = "2026-12-14".parseFromDayOrNull()!!
        assertEquals(org.bxkr.octodiary.screens.navsections.daybook.DayKind.WEEKEND, org.bxkr.octodiary.screens.navsections.daybook.classifyDay(sat, emptyList()).kind)
        assertEquals(org.bxkr.octodiary.screens.navsections.daybook.DayKind.SCHOOL_DAY, org.bxkr.octodiary.screens.navsections.daybook.classifyDay(mon, emptyList()).kind)

        val holidayItem = org.bxkr.octodiary.models.periods.PeriodScheduleItem(
            type = "holiday",
            title = "Зимние каникулы",
            description = null,
            date = "2026-12-14"
        )
        val status = org.bxkr.octodiary.screens.navsections.daybook.classifyDay(mon, listOf(holidayItem))
        assertEquals(org.bxkr.octodiary.screens.navsections.daybook.DayKind.HOLIDAY, status.kind)
        assertEquals("Зимние каникулы", status.title)
    }

    @Test
    fun configJsonExportImport_roundTripsAndRejectsInvalidJson() {
        val cfg = AppCustomization(
            lessonsViewMode = LessonsViewMode.LIST,
            effects = EffectsConfig(liquidGlassEnabled = false, windowAnimationsEnabled = false),
            elementOverrides = mapOf("top_title" to ElementOverride(visible = false, offsetX = 12f, offsetY = -8f, scale = 0.85f))
        )
        val json = CustomizationPrefs.exportToJson(cfg)
        val parsed = CustomizationPrefs.importFromJson(json)
        assertNotNull(parsed)
        assertEquals(LessonsViewMode.LIST, parsed!!.lessonsViewMode)
        assertFalse(parsed.effects.liquidGlassEnabled)
        assertEquals(false, parsed.elementOverrides["top_title"]?.visible)
        assertNull(CustomizationPrefs.importFromJson("{not-valid-json"))
    }

    @Test
    fun barSlotIndex_mapsTapCoordinatesDeterministicallyWithPaddingAndClamping() {
        // 500px wide, 3px padding each side -> usable = 494px -> ~98.8px per slot (5 items)
        assertEquals(0, computeBarSlotIndex(xPx = 10f, totalWidthPx = 500f, innerPaddingPx = 3f, itemCount = 5))
        assertEquals(0, computeBarSlotIndex(xPx = -20f, totalWidthPx = 500f, innerPaddingPx = 3f, itemCount = 5))
        assertEquals(2, computeBarSlotIndex(xPx = 250f, totalWidthPx = 500f, innerPaddingPx = 3f, itemCount = 5))
        assertEquals(4, computeBarSlotIndex(xPx = 495f, totalWidthPx = 500f, innerPaddingPx = 3f, itemCount = 5))
        assertEquals(4, computeBarSlotIndex(xPx = 999f, totalWidthPx = 500f, innerPaddingPx = 3f, itemCount = 5))
    }

    @Test
    fun solarRenderOrderAndHitTest_occludeRearPlanetsBehindSunAndPickFrontBody() {
        val items = listOf(
            org.bxkr.octodiary.screens.navsections.marks.SolarDepthItem("FrontMars", z = 120f, isSun = false, payload = "FrontMars"),
            org.bxkr.octodiary.screens.navsections.marks.SolarDepthItem("SUN", z = 0f, isSun = true, payload = "SUN"),
            org.bxkr.octodiary.screens.navsections.marks.SolarDepthItem("RearVenus", z = -95f, isSun = false, payload = "RearVenus"),
        )
        val ordered = org.bxkr.octodiary.screens.navsections.marks.sortSolarRenderOrder(items)
        // Farthest (RearVenus) must render first, then SUN (occludes RearVenus), then FrontMars
        assertEquals(listOf("RearVenus", "SUN", "FrontMars"), ordered.map { it.id })

        val hit = org.bxkr.octodiary.screens.navsections.marks.hitTestSolarBodiesFrontToBack(
            tapX = 100f,
            tapY = 100f,
            bodies = listOf(
                org.bxkr.octodiary.screens.navsections.marks.SolarHitCircle("Rear", 100f, 100f, z = -50f, radiusPx = 30f),
                org.bxkr.octodiary.screens.navsections.marks.SolarHitCircle("Front", 104f, 102f, z = 40f, radiusPx = 24f),
            )
        )
        assertEquals("Front", hit?.id)
    }

    @Test
    fun adaptiveMetricsAndBellCountdownAndCalculatorWeightAndLumMood_workAccurately() {
        val small = org.bxkr.octodiary.ui.adaptive.resolveAdaptiveMetrics(
            widthDp = 320, heightDp = 568, isLowRam = true, cpuCores = 4, profile = PerformanceProfile.AUTO
        )
        assertEquals(org.bxkr.octodiary.ui.adaptive.ScreenSizeTier.COMPACT_SMALL, small.tier)
        assertEquals(PerformanceProfile.ECO, small.effectiveTier)
        assertFalse(small.useNavRail)
        assertTrue(small.compactNavLabels)

        val tablet = org.bxkr.octodiary.ui.adaptive.resolveAdaptiveMetrics(
            widthDp = 834, heightDp = 1194, isLowRam = false, cpuCores = 8, profile = PerformanceProfile.AUTO
        )
        assertEquals(org.bxkr.octodiary.ui.adaptive.ScreenSizeTier.TABLET, tablet.tier)
        assertTrue(tablet.useNavRail)
        assertTrue(tablet.twoPane)

        val bells = LocalNotesStore.defaultBells()
        val inLesson = computeBellCountdown(nowMinutes = 8 * 60 + 50, bells = bells)
        assertTrue(inLesson.active && !inLesson.isBreak)
        assertEquals(1, inLesson.slotNumber)
        assertEquals(25, inLesson.minutesLeft)

        val onBreak = computeBellCountdown(nowMinutes = 9 * 60 + 20, bells = bells)
        assertTrue(onBreak.active && onBreak.isBreak)
        assertEquals(2, onBreak.slotNumber)
        assertEquals(5, onBreak.minutesLeft)

        val marks = listOf(simpleMark(4, weight = 1), simpleMark(4, weight = 1))
        assertEquals(1, org.bxkr.octodiary.screens.navsections.marks.computeMarksNeededWithWeight(marks, 4.5, 5, weight = 2))

        assertEquals(
            org.bxkr.octodiary.ui.cosmic.LumMood.DIZZY,
            org.bxkr.octodiary.ui.cosmic.pickLumMoodForContext(avgMark = 4.9, isWeekendOrHoliday = false, isChaos = true)
        )
        assertEquals(
            org.bxkr.octodiary.ui.cosmic.LumMood.SLEEPING,
            org.bxkr.octodiary.ui.cosmic.pickLumMoodForContext(avgMark = 4.9, isWeekendOrHoliday = true, isChaos = false)
        )
        assertEquals(
            org.bxkr.octodiary.ui.cosmic.LumMood.PROUD,
            org.bxkr.octodiary.ui.cosmic.pickLumMoodForContext(avgMark = 4.7, isWeekendOrHoliday = false, isChaos = false)
        )
    }

    @Test
    fun customizationPrefs_v7FieldsSurviveJsonRoundTrip() {
        val orig = AppCustomization(
            performanceProfile = PerformanceProfile.ECO,
            showMascot = false
        )
        val parsed = CustomizationPrefs.importFromJson(CustomizationPrefs.exportToJson(orig))
        assertNotNull(parsed)
        assertEquals(PerformanceProfile.ECO, parsed!!.performanceProfile)
        assertEquals(false, parsed.showMascot)
    }

    @Test
    fun customizationPrefs_partialAndNullJsonCoalescesWithoutNpe() {
        val partial = CustomizationPrefs.importFromJson("""{"lessonsViewMode":"LIST"}""")
        assertNotNull(partial)
        assertEquals(LessonsViewMode.LIST, partial!!.lessonsViewMode)
        assertEquals(NetworkRouteMode.AUTO, partial.network.routeMode)
        assertEquals(true, partial.effects.gyroscopeEnabled)
        assertEquals(WeatherType.OFF, partial.weather.type)
        assertEquals(PerformanceProfile.AUTO, partial.performanceProfile)
        assertTrue(partial.elementOverrides.isEmpty())
        assertTrue(partial.drawnPolygon.isEmpty())

        val nullHeavy = CustomizationPrefs.importFromJson(
            """{"weather":null,"effects":null,"network":{"proxyPort":999999,"bgSyncIntervalMinutes":0},"elementOverrides":null,"drawnPolygon":null}"""
        )
        assertNotNull(nullHeavy)
        assertEquals(WeatherType.OFF, nullHeavy!!.weather.type)
        assertEquals(true, nullHeavy.effects.liquidGlassEnabled)
        assertEquals(65535, nullHeavy.network.proxyPort)
        assertEquals(1, nullHeavy.network.bgSyncIntervalMinutes)
        assertTrue(nullHeavy.elementOverrides.isEmpty())
        assertTrue(nullHeavy.drawnPolygon.isEmpty())
    }

    @Test
    fun solarSystemClusters_mapsTenSubjectsStrictlyToEightRenderedPlanets() {
        val marks = (1..10).map { idx ->
            sampleMark(
                id = idx.toLong(),
                subjectId = idx.toLong(),
                subjectName = "Предмет $idx",
                value = "5",
                updated = "2026-09-14T10:0$idx:00Z"
            )
        }
        val clusters = org.bxkr.octodiary.screens.navsections.marks.buildSolarSystemClusters(marks, seed = 202607L)
        assertEquals(10, clusters.size)
        assertTrue(clusters.none { it.planet == org.bxkr.octodiary.screens.navsections.marks.SolarPlanet.Pluto })
        assertEquals(10, clusters.sumOf { it.marks.size })
    }

    @Test
    fun bellCountdown_handlesEarlyMorningPreLessonBreakAndAfterSchool() {
        val bells = LocalNotesStore.defaultBells()
        val early = computeBellCountdown(6 * 60, bells)
        assertEquals("Первый урок в 08:30", early.labelRu)

        val soon = computeBellCountdown(8 * 60 + 10, bells)
        assertEquals("До 1 урока 20 мин", soon.labelRu)
        assertTrue(soon.active)

        val inLesson = computeBellCountdown(8 * 60 + 45, bells)
        assertTrue(inLesson.active && !inLesson.isBreak)
        assertEquals(1, inLesson.slotNumber)

        val onBreak = computeBellCountdown(9 * 60 + 20, bells)
        assertTrue(onBreak.active && onBreak.isBreak)
        assertEquals(2, onBreak.slotNumber)

        val done = computeBellCountdown(17 * 60, bells)
        assertFalse(done.active)
        assertEquals("Звонки на сегодня завершены", done.labelRu)
    }

    @Test
    fun gradeRadarEngine_classifiesUpgradeRiskAndStablePriority() {
        val gson = com.google.gson.Gson()
        val json = """
            [
              {
                "subject_id": 1,
                "subject_name": "Алгебра",
                "average": "4.50",
                "average_by_all": "4.50",
                "dynamic": "UP",
                "year_mark": null,
                "periods": [{
                  "count": 4, "dynamic": "UP", "start": "01.01.2020", "end": "01.01.2035",
                  "start_iso": "2020-01-01", "end_iso": "2035-01-01",
                  "fixed_value": null, "target": null, "title": "Четверть", "value": "4.50",
                  "marks": [
                    {"id":1,"value":"5","weight":2,"date":"2026-12-01","control_form_name":"КР","comment":"","comment_exists":false,"created_at":"","is_exam":false,"is_point":false,"original_grade_system_type":"5","point_date":null,"updated_at":"","values":null},
                    {"id":2,"value":"4","weight":2,"date":"2026-12-02","control_form_name":"СР","comment":"","comment_exists":false,"created_at":"","is_exam":false,"is_point":false,"original_grade_system_type":"5","point_date":null,"updated_at":"","values":null}
                  ]
                }]
              },
              {
                "subject_id": 2,
                "subject_name": "История",
                "average": "3.40",
                "average_by_all": "3.40",
                "dynamic": "DOWN",
                "year_mark": null,
                "periods": [{
                  "count": 2, "dynamic": "DOWN", "start": "01.01.2020", "end": "01.01.2035",
                  "start_iso": "2020-01-01", "end_iso": "2035-01-01",
                  "fixed_value": null, "target": null, "title": "Четверть", "value": "3.40",
                  "marks": [
                    {"id":3,"value":"3","weight":1,"date":"2026-12-01","control_form_name":"Ответ","comment":"","comment_exists":false,"created_at":"","is_exam":false,"is_point":false,"original_grade_system_type":"5","point_date":null,"updated_at":"","values":null},
                    {"id":4,"value":"4","weight":1,"date":"2026-12-02","control_form_name":"Ответ","comment":"","comment_exists":false,"created_at":"","is_exam":false,"is_point":false,"original_grade_system_type":"5","point_date":null,"updated_at":"","values":null}
                  ]
                }]
              },
              {
                "subject_id": 3,
                "subject_name": "Физика",
                "average": "5.00",
                "average_by_all": "5.00",
                "dynamic": "UP",
                "year_mark": null,
                "periods": [{
                  "count": 1, "dynamic": "UP", "start": "01.01.2020", "end": "01.01.2035",
                  "start_iso": "2020-01-01", "end_iso": "2035-01-01",
                  "fixed_value": null, "target": null, "title": "Четверть", "value": "5.00",
                  "marks": [
                    {"id":5,"value":"5","weight":1,"date":"2026-12-01","control_form_name":"ЛР","comment":"","comment_exists":false,"created_at":"","is_exam":false,"is_point":false,"original_grade_system_type":"5","point_date":null,"updated_at":"","values":null}
                  ]
                }]
              }
            ]
        """.trimIndent()
        val type = object : com.google.gson.reflect.TypeToken<List<org.bxkr.octodiary.models.marklistsubject.MarkListSubjectItem>>() {}.type
        val subjects: List<org.bxkr.octodiary.models.marklistsubject.MarkListSubjectItem> = gson.fromJson(json, type)
        val radar = org.bxkr.octodiary.domain.GradeRadarEngine.compute(subjects)
        assertEquals(3, radar.size)
        assertEquals("Алгебра", radar[0].subjectName)
        assertEquals(org.bxkr.octodiary.domain.GradeRadarStatus.STEP_TO_UPGRADE, radar[0].status)
        assertTrue(radar[0].neededFives in 1..3)
        assertEquals("История", radar[1].subjectName)
        assertEquals(org.bxkr.octodiary.domain.GradeRadarStatus.AT_RISK, radar[1].status)
        assertEquals("Физика", radar[2].subjectName)
        assertEquals(org.bxkr.octodiary.domain.GradeRadarStatus.STABLE, radar[2].status)
        assertEquals(0, radar[2].neededFives)
    }

    @Test
    fun secureTokenStore_roundTripsAesGcmAndRejectsTampering() {
        val key = org.bxkr.octodiary.security.SecureTokenStore.generateSoftwareAesKey()
        val token = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.signature_payload_token"
        val enc1 = org.bxkr.octodiary.security.SecureTokenStore.encryptWithKey(token, key, provideIv = true)
        val enc2 = org.bxkr.octodiary.security.SecureTokenStore.encryptWithKey(token, key, provideIv = true)
        assertTrue(enc1.startsWith("enc:v1:"))
        assertFalse(enc1 == enc2)
        assertEquals(token, org.bxkr.octodiary.security.SecureTokenStore.decryptWithKey(enc1, key))
        assertEquals(token, org.bxkr.octodiary.security.SecureTokenStore.decryptWithKey(enc2, key))
        // Unprefixed plaintext passes through cleanly
        assertEquals(token, org.bxkr.octodiary.security.SecureTokenStore.decryptWithKey(token, key))
        // Tampered ciphertext fails authentication
        val tampered = enc1.dropLast(2) + (if (enc1.endsWith("AA")) "BB" else "AA")
        val failed = runCatching {
            org.bxkr.octodiary.security.SecureTokenStore.decryptWithKey(tampered, key)
        }.getOrNull()
        assertNull(failed)
    }

    @Test
    fun dataServiceAndDiaryCacheManager_operateWithoutLateinitCrashes() {
        DataService.reset()
        // Reading every previously-lateinit field on fresh/reset DataService must never throw
        assertEquals("", DataService.token)
        assertTrue(DataService.profile.children.isEmpty())
        assertTrue(DataService.marksDate.payload.isEmpty())
        assertNull(DataService.currentChildOrNull())
        assertTrue(DataService.uiState.value is DiaryUiState.Idle)

        val serialized = mapOf(
            "userId" to "[]",
            "sessionUser" to """{"a":"ok"}""",
            "profile" to """{"children":[{"id":42,"contingent_guid":"guid-42","first_name":"Иван","last_name":"Иванов","birth_date":"2010-01-01","class_level_id":9,"class_name":"9А","class_unit_id":100,"email":null,"enrollment_date":"","groups":[],"is_legal_representative":false,"middle_name":null,"parallel_curriculum_id":0,"phone":null,"representatives":[],"school":{"id":1,"name":"Школа 1","short_name":"Шк 1","county":"","principal":""},"sections":[],"sex":"M","snils":null,"sudir_account_exists":false,"sudir_login":null,"type":null,"user_id":42}],"hash":"h","profile":{"id":42,"user_id":42,"first_name":"Иван","last_name":"Иванов","middle_name":null,"birth_date":"","contract_id":null,"email":null,"phone":null,"sex":null,"snils":null,"type":"student"}}""",
            "eventCalendar" to "[]",
            "eventsRange" to "[1000,2000]",
            "marksDate" to """{"payload":[]}""",
            "marksSubject" to "[]",
            "homeworks" to "[]"
        )
        val loaded = DiaryCacheManager.loadAll(DataService, { k -> serialized[k] ?: "" })
        assertTrue(loaded)
        assertEquals(42L, DataService.currentChildOrNull()?.studentId)
        assertEquals("guid-42", DataService.currentChildOrNull()?.contingentGuid)
        assertNotNull(DiaryCacheManager.serializeField(DataService, "profile"))
        DataService.reset()
    }

    @Test
    fun shareFormattersAndHomeworkUrgency_formatCleanPlainTextAndUrgency() {
        val gson = com.google.gson.Gson()
        val evJson = """{"id":1,"subject_name":"Алгебра","start_at":"2026-12-16T08:30:00+03:00","finish_at":"2026-12-16T09:15:00+03:00","room_number":"304","homework":{"descriptions":["Стр. 12 № 4"]}}"""
        val ev = gson.fromJson(evJson, org.bxkr.octodiary.models.events.Event::class.java)
        val dayText = org.bxkr.octodiary.domain.formatDaySchedulePlainText("16 декабря", listOf(ev))
        assertTrue(dayText.contains("Расписание · 16 декабря"))
        assertTrue(dayText.contains("Алгебра"))
        assertTrue(dayText.contains("каб. 304"))
        assertEquals(listOf("Стр. 12 № 4"), ev.homework?.descriptions)

        val today = "2026-12-16".parseFromDay()
        assertEquals(
            org.bxkr.octodiary.domain.HomeworkUrgency.OVERDUE,
            org.bxkr.octodiary.domain.classifyHomeworkUrgency("2026-12-15", today)
        )
        assertEquals(
            org.bxkr.octodiary.domain.HomeworkUrgency.TODAY,
            org.bxkr.octodiary.domain.classifyHomeworkUrgency("2026-12-16", today)
        )
        assertEquals(
            org.bxkr.octodiary.domain.HomeworkUrgency.TOMORROW,
            org.bxkr.octodiary.domain.classifyHomeworkUrgency("2026-12-17", today)
        )
        assertEquals(
            org.bxkr.octodiary.domain.HomeworkUrgency.UPCOMING,
            org.bxkr.octodiary.domain.classifyHomeworkUrgency("not-a-date", today)
        )

        val hwJson = """[{"homework_entry_student_id":1,"subject_name":"Физика","homework":"Параграф 5","date":"2026-12-16","is_done":false,"attachments":[],"comments":[],"date_assigned_on":"","date_prepared_for":"","description":"","group_id":1,"has_teacher_answer":false,"homework_created_at":"","homework_entry_id":1,"homework_id":1,"homework_updated_at":"","lesson_date_time":"","materials":[],"subject_id":1,"type":"HW","written_answer":null}]"""
        val hwType = object : com.google.gson.reflect.TypeToken<List<org.bxkr.octodiary.models.homeworks2.Homework>>() {}.type
        val hws: List<org.bxkr.octodiary.models.homeworks2.Homework> = gson.fromJson(hwJson, hwType)
        val hwText = org.bxkr.octodiary.domain.formatActiveHomeworksPlainText(hws)
        assertTrue(hwText.contains("Активные домашние задания (1)"))
        assertTrue(hwText.contains("Физика: Параграф 5"))
    }

    @Test
    fun markListSubjectItem_currentPeriodIncludesEndOfDayAndFallsBackBetweenQuarters() {
        val gson = com.google.gson.Gson()
        val json = """
            {
              "subject_id": 10,
              "subject_name": "Алгебра",
              "average": "4.60",
              "average_by_all": "4.55",
              "dynamic": "UP",
              "year_mark": "5",
              "periods": [
                {
                  "count": 2, "dynamic": "UP", "start": "01.09", "end": "25.10",
                  "start_iso": "2026-09-01", "end_iso": "2026-10-25",
                  "fixed_value": "4", "target": null, "title": "1 четверть", "value": "4.20",
                  "marks": [
                    {"id":1,"value":"4","weight":1,"date":"2026-09-10","control_form_name":"Ответ","comment":"","comment_exists":false,"created_at":"","is_exam":false,"is_point":false,"original_grade_system_type":"5","point_date":null,"updated_at":"","values":null}
                  ]
                },
                {
                  "count": 1, "dynamic": "UP", "start": "05.11", "end": "28.12",
                  "start_iso": "2026-11-05", "end_iso": "2026-12-28",
                  "fixed_value": "5", "target": null, "title": "2 четверть", "value": "4.80",
                  "marks": [
                    {"id":2,"value":"5","weight":2,"date":"2026-11-12","control_form_name":"КР","comment":"","comment_exists":false,"created_at":"","is_exam":true,"is_point":false,"original_grade_system_type":"5","point_date":null,"updated_at":"","values":null}
                  ]
                }
              ]
            }
        """.trimIndent()
        val subj = gson.fromJson(json, org.bxkr.octodiary.models.marklistsubject.MarkListSubjectItem::class.java)
        val endOfQuarterEvening = "2026-10-25T19:45:00+03:00".parseLongDateOrNull()!!.time
        assertEquals("1 четверть", subj.resolveCurrentPeriod(endOfQuarterEvening)?.title)

        // Between quarters (summer / demo dates) -> falls back to latest period with marks instead of null
        val betweenQuarters = "2026-10-30T12:00:00+03:00".parseLongDateOrNull()!!.time
        assertEquals("2 четверть", subj.resolveCurrentPeriod(betweenQuarters)?.title)
    }

    @Test
    fun customizationPrefs_v9FieldsClampsAndBellPresetsWorkCleanly() {
        val cfg = AppCustomization(
            buttons = ButtonsCustomConfig(liquidGlassOverflow = 0f),
            weather = WeatherConfig(particleCount = 135),
            gpaFiveThreshold = 4.60,
            gpaFourThreshold = 3.60,
            bellPresetId = BellPreset.SHORTENED_35.name,
            showUpcomingTestsCard = false,
            showAttendanceCard = true,
        )
        val roundTripped = CustomizationPrefs.importFromJson(CustomizationPrefs.exportToJson(cfg))
        assertNotNull(roundTripped)
        assertEquals(0f, roundTripped!!.buttons.liquidGlassOverflow, 0.001f)
        assertEquals(135, roundTripped.weather.particleCount)
        assertEquals(4.60, roundTripped.gpaFiveThreshold, 0.001)
        assertEquals(3.60, roundTripped.gpaFourThreshold, 0.001)
        assertEquals(BellPreset.SHORTENED_35.name, roundTripped.bellPresetId)
        assertFalse(roundTripped.showUpcomingTestsCard)
        assertTrue(roundTripped.showAttendanceCard)

        // Legacy partial JSON preserves safe v9 defaults and clamps invalid values
        val clamped = CustomizationPrefs.importFromJson(
            """{"gpaFiveThreshold":9.9,"gpaFourThreshold":1.2,"bellPresetId":"UNKNOWN_PRESET"}"""
        )
        assertNotNull(clamped)
        assertEquals(4.90, clamped!!.gpaFiveThreshold, 0.001)
        assertEquals(3.50, clamped.gpaFourThreshold, 0.001)
        assertEquals(BellPreset.STANDARD_830.name, clamped.bellPresetId)
        assertTrue(clamped.showUpcomingTestsCard)
        assertTrue(clamped.showAttendanceCard)

        // All bell presets have strictly ascending non-overlapping slots
        BellPreset.values().forEach { preset ->
            val slots = LocalNotesStore.presetBells(preset)
            assertTrue(slots.size >= 6)
            var prevEnd = -1
            slots.forEach { slot ->
                val s = parseTimeToMinutes(slot.start)!!
                val e = parseTimeToMinutes(slot.end)!!
                assertTrue(e > s)
                assertTrue(s >= prevEnd)
                prevEnd = e
            }
        }
        assertEquals("2026-02-28", computePreviousDayKey("2026-03-01"))
    }

    @Test
    fun gradeRadarEngine_handlesCustomThresholdsMarkDynamicsAndPeriodComparison() {
        assertEquals(4, org.bxkr.octodiary.domain.GradeRadarEngine.roundGrade(4.60, 4.65, 3.65))
        assertEquals(5, org.bxkr.octodiary.domain.GradeRadarEngine.roundGrade(4.60, 4.60, 3.60))
        assertEquals(5, org.bxkr.octodiary.domain.GradeRadarEngine.roundGrade(4.50, 4.50, 3.50))
        assertEquals(3, org.bxkr.octodiary.domain.GradeRadarEngine.roundGrade(3.49, 4.50, 3.50))
        assertEquals(2, org.bxkr.octodiary.domain.GradeRadarEngine.roundGrade(2.30, 4.50, 3.50))

        val gson = com.google.gson.Gson()
        val json = """
            [
              {
                "subject_id": 1,
                "subject_name": "Алгебра",
                "average": "4.50",
                "average_by_all": "4.35",
                "dynamic": "UP",
                "year_mark": null,
                "periods": [
                  {
                    "count": 2, "dynamic": "DOWN", "start": "01.09", "end": "25.10",
                    "start_iso": "2020-01-01", "end_iso": "2020-03-01",
                    "fixed_value": "4", "target": null, "title": "1 четверть", "value": "4.20",
                    "marks": [
                      {"id":1,"value":"4","weight":1,"date":"2020-01-10","control_form_name":"Ответ","comment":"","comment_exists":false,"created_at":"","is_exam":false,"is_point":false,"original_grade_system_type":"5","point_date":null,"updated_at":"","values":null}
                    ]
                  },
                  {
                    "count": 2, "dynamic": "UP", "start": "01.01", "end": "31.12",
                    "start_iso": "2020-04-01", "end_iso": "2035-01-01",
                    "fixed_value": null, "target": null, "title": "2 четверть", "value": "4.50",
                    "marks": [
                      {"id":12,"value":"5","weight":2,"date":"2026-12-05","control_form_name":"КР","comment":"","comment_exists":false,"created_at":"","is_exam":true,"is_point":false,"original_grade_system_type":"5","point_date":null,"updated_at":"","values":null},
                      {"id":11,"value":"4","weight":2,"date":"2026-12-01","control_form_name":"СР","comment":"","comment_exists":false,"created_at":"","is_exam":false,"is_point":false,"original_grade_system_type":"5","point_date":null,"updated_at":"","values":null}
                    ]
                  }
                ]
              }
            ]
        """.trimIndent()
        val type = object : com.google.gson.reflect.TypeToken<List<org.bxkr.octodiary.models.marklistsubject.MarkListSubjectItem>>() {}.type
        val subjects: List<org.bxkr.octodiary.models.marklistsubject.MarkListSubjectItem> = gson.fromJson(json, type)

        // At 4.50 threshold -> already stable 5; at 4.65 threshold -> step to upgrade
        val radar450 = org.bxkr.octodiary.domain.GradeRadarEngine.compute(subjects, fiveThreshold = 4.50, fourThreshold = 3.50)
        assertEquals(org.bxkr.octodiary.domain.GradeRadarStatus.STABLE, radar450.first().status)
        assertEquals(0, radar450.first().neededFives)

        val radar465 = org.bxkr.octodiary.domain.GradeRadarEngine.compute(subjects, fiveThreshold = 4.65, fourThreshold = 3.65)
        assertEquals(org.bxkr.octodiary.domain.GradeRadarStatus.STEP_TO_UPGRADE, radar465.first().status)
        assertTrue(radar465.first().neededFives >= 2)

        // Dynamics sorts chronologically (4 on Dec 1 -> 4.00, then 5^2 on Dec 5 -> (8+10)/4 = 4.50)
        val dynamics = org.bxkr.octodiary.domain.GradeRadarEngine.computeMarkDynamics(subjects.first().currentPeriod!!.marks)
        assertEquals(listOf(4.0, 4.5), dynamics)

        // Period comparison computes delta 4.50 - 4.00 = +0.50 (period 1 weighted avg = 4.00, period 2 = 4.50)
        val comparison = org.bxkr.octodiary.domain.GradeRadarEngine.computePeriodComparison(subjects, 4.65, 3.65)
        assertEquals(1, comparison.size)
        assertEquals(2, comparison.first().periods.size)
        assertEquals(0.5, comparison.first().lastDelta!!, 0.01)
        assertEquals(4, comparison.first().projectedYearMark)
        assertEquals(4.50, org.bxkr.octodiary.domain.GradeRadarEngine.computeOverallGpa(subjects)!!, 0.001)
    }

    @Test
    fun academicInsightsEngine_extractsUpcomingTestsAndBuildsAttendanceSummary() {
        val gson = com.google.gson.Gson()
        val nowMs = "2026-12-16T08:00:00+03:00".parseLongDateOrNull()!!.time
        val eventsJson = """
            [
              {"id":1,"subject_id":10,"subject_name":"Алгебра","lesson_name":"Контрольная работа по тригонометрии","start_at":"2026-12-17T09:00:00+03:00","finish_at":"2026-12-17T09:45:00+03:00","cancelled":false,"source":"PLAN"},
              {"id":2,"subject_id":11,"subject_name":"Биология","lesson_name":"Анализ контрольной работы. Экология","start_at":"2026-12-17T10:00:00+03:00","finish_at":"2026-12-17T10:45:00+03:00","cancelled":false,"source":"PLAN"},
              {"id":3,"subject_id":12,"subject_name":"Физика","lesson_name":"Обычный урок","control":{"name":"СР"},"start_at":"2026-12-18T11:00:00+03:00","finish_at":"2026-12-18T11:45:00+03:00","cancelled":false,"source":"PLAN","is_missed_lesson":true,"nonattendance_reason_id":2},
              {"id":4,"subject_id":13,"subject_name":"История","lesson_name":"Контрольная работа отменена","start_at":"2026-12-18T12:00:00+03:00","finish_at":"2026-12-18T12:45:00+03:00","cancelled":true,"source":"PLAN"}
            ]
        """.trimIndent()
        val evType = object : com.google.gson.reflect.TypeToken<List<org.bxkr.octodiary.models.events.Event>>() {}.type
        val events: List<org.bxkr.octodiary.models.events.Event> = gson.fromJson(eventsJson, evType)

        val hwJson = """
            [
              {"homework_entry_student_id":101,"subject_id":14,"subject_name":"Русский язык","homework":"Подготовиться к диктанту","date":"2026-12-19","is_done":false,"attachments":[],"comments":[],"date_assigned_on":"","date_prepared_for":"2026-12-19","description":"","group_id":1,"has_teacher_answer":false,"homework_created_at":"","homework_entry_id":101,"homework_id":101,"homework_updated_at":"","lesson_date_time":"","materials":[],"type":"HW","written_answer":null},
              {"homework_entry_student_id":102,"subject_id":15,"subject_name":"Химия","homework":"Тест выполнен","date":"2026-12-19","is_done":true,"attachments":[],"comments":[],"date_assigned_on":"","date_prepared_for":"2026-12-19","description":"","group_id":1,"has_teacher_answer":false,"homework_created_at":"","homework_entry_id":102,"homework_id":102,"homework_updated_at":"","lesson_date_time":"","materials":[],"type":"HW","written_answer":null}
            ]
        """.trimIndent()
        val hwType = object : com.google.gson.reflect.TypeToken<List<org.bxkr.octodiary.models.homeworks2.Homework>>() {}.type
        val homeworks: List<org.bxkr.octodiary.models.homeworks2.Homework> = gson.fromJson(hwJson, hwType)

        val tests = org.bxkr.octodiary.domain.AcademicInsightsEngine.extractUpcomingTests(events, homeworks, nowMs = nowMs)
        // Expected: Алгебра (CONTROL_WORK), Физика (control flag), Русский язык (DICTATION).
        // Excluded: Биология (post-review "Анализ контрольной работы"), История (cancelled), Химия (is_done=true).
        assertEquals(3, tests.size)
        assertEquals("Алгебра", tests[0].subjectName)
        assertEquals(org.bxkr.octodiary.domain.ControlWorkKind.CONTROL_WORK, tests[0].kind)
        assertEquals("Физика", tests[1].subjectName)
        assertEquals("Русский язык", tests[2].subjectName)
        assertEquals(org.bxkr.octodiary.domain.ControlWorkKind.DICTATION, tests[2].kind)

        val visitsJson = """
            {"payload":[
              {"date":"2026-12-16","visits":[{"in":"08:20","out":"14:40","duration":"6 ч. 20 мин.","short_name":"Школа 1","address":"Ул. Мира","is_warning":false,"type":"COMMON"}]},
              {"date":"2026-12-15","visits":[{"in":"-","out":"-","duration":"-","short_name":null,"address":null,"is_warning":true,"type":null}]}
            ]}
        """.trimIndent()
        val visits = gson.fromJson(visitsJson, org.bxkr.octodiary.models.visits.VisitsResponse::class.java)
        val summary = org.bxkr.octodiary.domain.AcademicInsightsEngine.buildAttendanceSummary(visits, events, todayIso = "2026-12-16")
        assertEquals(3, summary.recordedDays) // Dec 16, Dec 15 from visits + Dec 18 missed lesson from events
        assertEquals(1, summary.presentDays)
        assertEquals(1, summary.warningDays)
        assertEquals("08:20", summary.avgEntryTime)
        assertEquals("14:40", summary.avgExitTime)
        assertEquals(1, summary.missedLessons.size)
        assertEquals("Физика", summary.missedLessons.first().subjectName)
        assertEquals("08:20", summary.todayEntry?.entryTime)
    }

    @Test
    fun icsExporter_generatesEscapedRfc5545CalendarSkippingCancelled() {
        val gson = com.google.gson.Gson()
        val evJson = """
            [
              {"id":1,"subject_name":"Алгебра, часть 1; база","room_name":"Кабинет","room_number":"304","building_name":"Корпус 2","lesson_theme":"Степени\\корни","homework":{"descriptions":["Стр. 10, № 1; повторить"]},"start_at":"2026-12-16T08:30:00+03:00","finish_at":"2026-12-16T09:15:00+03:00","cancelled":false,"source":"PLAN"},
              {"id":2,"subject_name":"Отмененный урок","start_at":"2026-12-16T09:25:00+03:00","finish_at":"2026-12-16T10:10:00+03:00","cancelled":true,"source":"PLAN"}
            ]
        """.trimIndent()
        val evType = object : com.google.gson.reflect.TypeToken<List<org.bxkr.octodiary.models.events.Event>>() {}.type
        val events: List<org.bxkr.octodiary.models.events.Event> = gson.fromJson(evJson, evType)

        val ics = org.bxkr.octodiary.domain.IcsExporter.exportScheduleToIcs(events, calendarName = "MySchool Clean")
        assertTrue(ics.startsWith("BEGIN:VCALENDAR\r\n"))
        assertTrue(ics.contains("END:VCALENDAR\r\n"))
        assertEquals(1, Regex("BEGIN:VEVENT").findAll(ics).count())
        assertTrue(ics.contains("DTSTART:20261216T053000Z"))
        assertTrue(ics.contains("DTEND:20261216T061500Z"))
        assertTrue(ics.contains("SUMMARY:Алгебра\\, часть 1\\; база"))
        assertTrue(ics.contains("LOCATION:Каб. 304\\, Корпус 2"))
        assertFalse(ics.contains("Отмененный урок"))

        // Verify line folding for long lines
        val folded = org.bxkr.octodiary.domain.IcsExporter.foldIcsLine("DESCRIPTION:" + "A".repeat(120))
        assertTrue(folded.contains("\r\n "))
        assertTrue(folded.split("\r\n").all { it.toByteArray(Charsets.UTF_8).size <= 75 })
    }

    @Test
    fun dataServiceWeekBoundsContractIdAndWidgetModels_behaveAccurately() {
        // Sunday 2026-09-20 with Monday-start and weeksAfter=1 must start Monday 2026-09-14 and end Sunday 2026-09-27
        val sunday = "2026-09-20".parseFromDayOrNull()!!
        val (start, end) = DataService.computeWeekBounds(
            anchor = sunday,
            weeksBefore = 0,
            weeksAfter = 1,
            weekStartsAlwaysMonday = true
        )
        assertEquals("2026-09-14", start.formatToDay())
        assertEquals("2026-09-27", end.formatToDay())

        assertEquals(47L, DataService.parseContractId(47.0))
        assertEquals(47L, DataService.parseContractId(" 47 "))
        assertNull(DataService.parseContractId(0))
        assertNull(DataService.parseContractId("invalid"))

        // DiaryCacheManager hydrates visits on Diary.MySchool as well as Diary.MES
        DataService.reset()
        DataService.subsystem = Diary.MySchool
        val cacheMap = mapOf(
            "userId" to "[]",
            "sessionUser" to """{"a":"ok"}""",
            "profile" to """{"children":[{"id":42,"contingent_guid":"guid-42","contract_id":99,"first_name":"Иван","last_name":"Иванов","birth_date":"2010-01-01","class_level_id":9,"class_name":"9А","class_unit_id":100,"email":null,"enrollment_date":"","groups":[],"is_legal_representative":false,"middle_name":null,"parallel_curriculum_id":0,"phone":null,"representatives":[],"school":{"id":1,"name":"Школа 1","short_name":"Шк 1","county":"","principal":""},"sections":[],"sex":"M","snils":null,"sudir_account_exists":false,"sudir_login":null,"type":null,"user_id":42}],"hash":"h","profile":{"id":42,"user_id":42,"first_name":"Иван","last_name":"Иванов","middle_name":null,"birth_date":"","contract_id":null,"email":null,"phone":null,"sex":null,"snils":null,"type":"student"}}""",
            "eventCalendar" to "[]",
            "eventsRange" to "[1000,2000]",
            "marksDate" to """{"payload":[]}""",
            "marksSubject" to "[]",
            "homeworks" to "[]",
            "visits" to """{"payload":[{"date":"2026-12-16","visits":[{"in":"08:15","out":"14:10","duration":"5 ч.","is_warning":false}]}]}"""
        )
        assertTrue(DiaryCacheManager.loadAll(DataService, { k -> cacheMap[k] ?: "" }))
        assertEquals(1, DataService.visits.payload.size)
        assertEquals(99L, DataService.parseContractId(DataService.currentChildOrNull()?.contractId))
        DataService.reset()

        // Widget helpers & models
        assertEquals("Каб. ИТ-3", org.bxkr.octodiary.widget.formatWidgetRoom("ИТ-3", "ИТ-3"))
        assertEquals("Каб. 304", org.bxkr.octodiary.widget.formatWidgetRoom("Кабинет", "304"))
        assertEquals("Спортзал", org.bxkr.octodiary.widget.formatWidgetRoom("Спортзал", null))

        val gson = com.google.gson.Gson()
        val evListType = object : com.google.gson.reflect.TypeToken<List<org.bxkr.octodiary.models.events.Event>>() {}.type
        val widgetEvents: List<org.bxkr.octodiary.models.events.Event> = gson.fromJson(
            """[
              {"id":1,"subject_name":"Алгебра","room_name":"Кабинет","room_number":"304","start_at":"2026-12-16T08:30:00+03:00","finish_at":"2026-12-16T09:15:00+03:00","cancelled":false,"source":"PLAN"},
              {"id":2,"subject_name":"Физика","room_name":"ИТ-3","room_number":"ИТ-3","start_at":"2026-12-16T09:25:00+03:00","finish_at":"2026-12-16T10:10:00+03:00","cancelled":false,"source":"PLAN"},
              {"id":3,"subject_name":"Отменен","start_at":"2026-12-16T10:30:00+03:00","finish_at":"2026-12-16T11:15:00+03:00","cancelled":true,"source":"PLAN"}
            ]""",
            evListType
        )
        val midFirstMs = "2026-12-16T08:50:00+03:00".parseLongDateOrNull()!!.time
        val scheduleModel = org.bxkr.octodiary.widget.buildScheduleWidgetModel(
            events = widgetEvents,
            nowMs = midFirstMs,
            bells = LocalNotesStore.defaultBells()
        )
        assertEquals(2, scheduleModel.rows.size)
        assertTrue(scheduleModel.rows[0].isActive)
        assertTrue(scheduleModel.rows[1].isNext)
        assertEquals("Каб. ИТ-3", scheduleModel.rows[1].room)

        val gpaModel = org.bxkr.octodiary.widget.buildGpaWidgetModel(
            subjects = emptyList(),
            events = widgetEvents,
            homeworks = emptyList(),
            fiveThreshold = 4.60,
            fourThreshold = 3.60,
            nowMs = midFirstMs
        )
        assertEquals("--", gpaModel.gpaText)
        assertEquals("5 >= 4.60", gpaModel.thresholdLabel)
        assertEquals(0, gpaModel.activeHomeworksCount)
    }

    @Test
    fun formatPortalHttpError_handlesJsonHtmlAnd403Cleanly() {
        val html403 = formatPortalHttpError(403, "<!DOCTYPE html><html><title>403 Forbidden - Qrator</title></html>")
        assertTrue(html403.contains("HTTP 403"))
        assertTrue(html403.contains("VPN"))
        assertFalse(html403.contains("<html"))

        val json403 = formatPortalHttpError(403, """{"message":"Доступ запрещен"}""")
        assertTrue(json403.contains("HTTP 403"))
        assertTrue(json403.contains("войдите заново"))
        assertFalse(json403.contains("{"))

        val json500 = formatPortalHttpError(500, """{"description":"Временная ошибка базы"}""")
        assertEquals("Ошибка сервера (HTTP 500): Временная ошибка базы", json500)
        assertEquals(
            org.bxkr.octodiary.network.NetworkService.MESRole.PARENT,
            DataService.alternateRoleHeader(org.bxkr.octodiary.network.NetworkService.MESRole.STUDENT)
        )
        assertEquals(
            org.bxkr.octodiary.network.NetworkService.MESRole.STUDENT,
            DataService.alternateRoleHeader(org.bxkr.octodiary.network.NetworkService.MESRole.PARENT)
        )
    }

    @Test
    fun mapShortSubjectMarkToFull_preservesAverageMarksAndSubjectMetadata() {
        val gson = com.google.gson.Gson()
        val shortJson = """
            {
              "subject_id": 77,
              "subject_name": "Алгебра",
              "average": "4.67",
              "count": 2,
              "dynamic": "UP",
              "period": "2 четверть",
              "start": "2026-11-05",
              "end": "2026-12-28",
              "fixed_value": null,
              "target": null,
              "marks": [
                {"id":1,"value":"5","weight":2,"date":"2026-11-12","control_form_name":"КР","comment":"","comment_exists":false,"created_at":null,"criteria":[],"is_exam":true,"is_point":false,"original_grade_system_type":"5","point_date":null,"updated_at":null,"values":[]}
              ]
            }
        """.trimIndent()
        val shortItem = gson.fromJson(
            shortJson,
            org.bxkr.octodiary.models.marklistsubjectshort.MarkListSubjectItem::class.java
        )
        val mapped = DataService.mapShortSubjectMarkToFull(shortItem)
        assertEquals(77L, mapped.subjectId)
        assertEquals("Алгебра", mapped.subjectName)
        assertEquals("4.67", mapped.average)
        assertEquals(1, mapped.periods?.size)
        assertEquals("2 четверть", mapped.periods?.first()?.title)
        assertEquals(1, mapped.periods?.first()?.marks?.size)
        assertEquals("5", mapped.periods?.first()?.marks?.first()?.value)
    }

    @Test
    fun gdzResolver_extractsGradeSubjectNumbersAndDirectGdzUrls() {
        assertEquals(9, org.bxkr.octodiary.domain.GdzResolver.parseGradeFromClassName("9А"))
        assertEquals(10, org.bxkr.octodiary.domain.GdzResolver.parseGradeFromClassName("10-Б"))
        assertEquals(7, org.bxkr.octodiary.domain.GdzResolver.resolveStudentGrade(null, overrideGrade = 7))

        assertEquals(
            "Алгебра" to "algebra",
            org.bxkr.octodiary.domain.GdzResolver.mapSubjectToGdz("Алгебра и начала математического анализа")
        )
        assertEquals(
            "Геометрия" to "geometria",
            org.bxkr.octodiary.domain.GdzResolver.mapSubjectToGdz("Геометрия")
        )
        assertEquals(
            "Английский язык" to "english",
            org.bxkr.octodiary.domain.GdzResolver.mapSubjectToGdz("Английский язык")
        )
        assertEquals(
            "Обществознание" to "obshhestvoznanie",
            org.bxkr.octodiary.domain.GdzResolver.mapSubjectToGdz("Обществознание")
        )
        assertEquals(
            "Окружающий мир" to "okruzhajushhij_mir",
            org.bxkr.octodiary.domain.GdzResolver.mapSubjectToGdz("Окружающий мир")
        )
        assertEquals(
            "Русский язык" to "russkii_yazik",
            org.bxkr.octodiary.domain.GdzResolver.mapSubjectToGdz("Родной (русский) язык")
        )
        assertNull(org.bxkr.octodiary.domain.GdzResolver.mapSubjectToGdz("Физическая культура"))
        assertNull(org.bxkr.octodiary.domain.GdzResolver.mapSubjectToGdz("Музыка"))

        val tasks = org.bxkr.octodiary.domain.GdzResolver.extractHomeworkTasks(
            "Параграф 19, стр. 42, номера 412-415"
        )
        assertEquals(listOf("412", "413", "414", "415", "42", "19"), tasks.map { it.number })
        assertEquals(org.bxkr.octodiary.domain.GdzTaskKind.EXERCISE, tasks[0].kind)
        assertEquals(org.bxkr.octodiary.domain.GdzTaskKind.PAGE, tasks[4].kind)
        assertEquals(org.bxkr.octodiary.domain.GdzTaskKind.PARAGRAPH, tasks[5].kind)

        // Word counts like "180 слов" must NOT be mistaken for exercise numbers
        val essayTasks = org.bxkr.octodiary.domain.GdzResolver.extractHomeworkTasks("Написать эссе 180 слов")
        assertTrue(essayTasks.isEmpty())

        // Catalog HTML parsing (including multi-grade textbook path and supplemental detection)
        val catalogHtml = """
            <a class="book__link" href="/class-7/geometria/atanasyan-7-9/" title="ГДЗ Геометрия 7-9 класс Атанасян">A</a>
            <a class="book__link" href="/class-9/geometria/rabochaya-tetrad-atanasyan/" title="ГДЗ Геометрия 9 класс рабочая тетрадь Атанасян">W</a>
            <a class="book__link" href="/class-9/geometria/merzlyak/" title="ГДЗ Геометрия 9 класс Мерзляк">M</a>
            <a class="other" href="/class-9/geometria/ignored/" title="Ignored">I</a>
        """.trimIndent()
        val books = org.bxkr.octodiary.domain.GdzResolver.parseBooksFromCatalogHtml(catalogHtml, "geometria")
        assertEquals(3, books.size)
        assertEquals("/class-7/geometria/atanasyan-7-9/", books[0].path)
        assertFalse(books[0].isSupplemental)
        assertTrue(books[1].isSupplemental)

        // Preferred book selection: savedBookPath -> savedAuthor (non-supplemental) -> first primary
        assertEquals(
            "/class-9/geometria/merzlyak/",
            org.bxkr.octodiary.domain.GdzResolver.pickPreferredBook(books, "/class-9/geometria/merzlyak/", "Атанасян")?.path
        )
        assertEquals(
            "/class-7/geometria/atanasyan-7-9/",
            org.bxkr.octodiary.domain.GdzResolver.pickPreferredBook(books, null, "Атанасян")?.path
        )
        assertEquals(
            "/class-7/geometria/atanasyan-7-9/",
            org.bxkr.octodiary.domain.GdzResolver.pickPreferredBook(books, null, null)?.path
        )

        // Exact task URL matching across real gdz.ru formats (never Yandex/Google site: search)
        val makarychevHtml = """<a href="/class-9/algebra/makarichev-14/task-412/">412</a>"""
        val makUrl = org.bxkr.octodiary.domain.GdzResolver.findBestTaskUrlInBookHtml(
            "/class-9/algebra/makarichev-14/",
            makarychevHtml,
            org.bxkr.octodiary.domain.GdzTaskRef(org.bxkr.octodiary.domain.GdzTaskKind.EXERCISE, "412", "номер 412", "ГДЗ № 412")
        )
        assertEquals("https://gdz.ru/class-9/algebra/makarichev-14/task-412/", makUrl)

        val russianHtml = """<a href="/class-9/russkii_yazik/barhudarov-kruchkov-9/88-nom/">88</a>"""
        val rusUrl = org.bxkr.octodiary.domain.GdzResolver.findBestTaskUrlInBookHtml(
            "/class-9/russkii_yazik/barhudarov-kruchkov-9/",
            russianHtml,
            org.bxkr.octodiary.domain.GdzTaskRef(org.bxkr.octodiary.domain.GdzTaskKind.EXERCISE, "88", "упражнение 88", "ГДЗ упр. 88")
        )
        assertEquals("https://gdz.ru/class-9/russkii_yazik/barhudarov-kruchkov-9/88-nom/", rusUrl)

        val atanasyanHtml = """
            <a href="/class-7/geometria/atanasyan-7-9/11-chapter-1025/">1025</a>
            <a href="/class-7/geometria/atanasyan-7-9/42-str/">стр 42</a>
        """.trimIndent()
        val geoUrl = org.bxkr.octodiary.domain.GdzResolver.findBestTaskUrlInBookHtml(
            "/class-7/geometria/atanasyan-7-9/",
            atanasyanHtml,
            org.bxkr.octodiary.domain.GdzTaskRef(org.bxkr.octodiary.domain.GdzTaskKind.EXERCISE, "1025", "номер 1025", "ГДЗ № 1025")
        )
        assertEquals("https://gdz.ru/class-7/geometria/atanasyan-7-9/11-chapter-1025/", geoUrl)
        // Chapter number 11 in "11-chapter-1025" must NOT be mistaken for exercise № 11
        val wrongChapterMatch = org.bxkr.octodiary.domain.GdzResolver.findBestTaskUrlInBookHtml(
            "/class-7/geometria/atanasyan-7-9/",
            atanasyanHtml,
            org.bxkr.octodiary.domain.GdzTaskRef(org.bxkr.octodiary.domain.GdzTaskKind.EXERCISE, "11", "номер 11", "ГДЗ № 11")
        )
        assertNull(wrongChapterMatch)
        val pageUrl = org.bxkr.octodiary.domain.GdzResolver.findBestTaskUrlInBookHtml(
            "/class-7/geometria/atanasyan-7-9/",
            atanasyanHtml,
            org.bxkr.octodiary.domain.GdzTaskRef(org.bxkr.octodiary.domain.GdzTaskKind.PAGE, "42", "стр 42", "ГДЗ стр. 42")
        )
        assertEquals("https://gdz.ru/class-7/geometria/atanasyan-7-9/42-str/", pageUrl)

        val physHtml = """<a href="/class-9/fizika/peryshkin-gutnik/1-19-1/">§ 19</a>"""
        val parUrl = org.bxkr.octodiary.domain.GdzResolver.findBestTaskUrlInBookHtml(
            "/class-9/fizika/peryshkin-gutnik/",
            physHtml,
            org.bxkr.octodiary.domain.GdzTaskRef(org.bxkr.octodiary.domain.GdzTaskKind.PARAGRAPH, "19", "параграф 19", "ГДЗ § 19")
        )
        assertEquals("https://gdz.ru/class-9/fizika/peryshkin-gutnik/1-19-1/", parUrl)

        val resolvedUrls = listOfNotNull(makUrl, rusUrl, geoUrl, pageUrl, parUrl)
        assertEquals(5, resolvedUrls.size)
        for (u in resolvedUrls) {
            assertTrue(u.startsWith("https://gdz.ru/"))
            assertFalse(u.contains("yandex.ru"))
            assertFalse(u.contains("google.com"))
            assertFalse(u.contains("site:"))
        }
    }

    private fun sampleMark(
        id: Long,
        subjectId: Long,
        subjectName: String,
        value: String,
        updated: String,
    ) = Mark(
        comment = "",
        commentExists = false,
        controlFormName = "Работа",
        createdAt = updated,
        criteria = null,
        lessonDate = "2026-09-14",
        id = id,
        isExam = false,
        isPoint = false,
        originalGradeSystemType = "5",
        pointDate = null,
        subjectId = subjectId,
        subjectName = subjectName,
        updatedAt = updated,
        value = value,
        values = null,
        weight = 1,
    )
}
