package org.bxkr.octodiary

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.bxkr.octodiary.models.avatar.Avatar
import org.bxkr.octodiary.models.classmembers.ClassMember
import org.bxkr.octodiary.models.classranking.RankingMember
import org.bxkr.octodiary.models.curriculum.ParallelCurriculum
import org.bxkr.octodiary.models.curriculum.SubjectListItem
import org.bxkr.octodiary.models.daysbalanceinfo.DaysBalanceInfo
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.models.govexams.GovExamsResponse
import org.bxkr.octodiary.models.homeworks2.Homework
import org.bxkr.octodiary.models.marklistdate.MarkListDate
import org.bxkr.octodiary.models.marklistsubject.MarkListSubjectItem
import org.bxkr.octodiary.models.mealbalance.MealBalance
import org.bxkr.octodiary.models.mealsmenucomplexes.MealsMenuComplexes
import org.bxkr.octodiary.models.notifications.NotificationItem
import org.bxkr.octodiary.models.periods.PeriodScheduleItem
import org.bxkr.octodiary.models.persondata.PersonData
import org.bxkr.octodiary.models.profile.ProfileResponse
import org.bxkr.octodiary.models.profilesid.ProfilesId
import org.bxkr.octodiary.models.schoolinfo.SchoolInfo
import org.bxkr.octodiary.models.sessionuser.SessionUser
import org.bxkr.octodiary.models.subjectranking.SubjectRanking
import org.bxkr.octodiary.models.visits.VisitsResponse

/**
 * Explicit, non-reflective cache serializer/deserializer for [DataService] fields.
 * Replaces fragile `javaClass.getDeclaredField(...)` reflection so R8/ProGuard shrinking
 * can never break cache persistence or cold-start offline hydration.
 */
object DiaryCacheManager {
    const val SCHEMA_VERSION = 2
    const val KEY_SCHEMA_VERSION = "cache_schema_version"
    const val KEY_AGE = "age"

    private val listEventType = object : TypeToken<List<Event>>() {}.type
    private val listLongType = object : TypeToken<List<Long>>() {}.type
    private val listRankingType = object : TypeToken<List<RankingMember>>() {}.type
    private val listClassMembersType = object : TypeToken<List<ClassMember>>() {}.type
    private val listMarksSubjectType = object : TypeToken<List<MarkListSubjectItem>>() {}.type
    private val listHomeworksType = object : TypeToken<List<Homework>>() {}.type
    private val listSubjectRankingType = object : TypeToken<List<SubjectRanking>>() {}.type
    private val listAvatarsType = object : TypeToken<List<Avatar>>() {}.type
    private val listNotificationsType = object : TypeToken<List<NotificationItem>>() {}.type
    private val listSubjectsType = object : TypeToken<List<SubjectListItem>>() {}.type
    private val listPeriodsType = object : TypeToken<List<PeriodScheduleItem>>() {}.type

    fun serializeField(data: DataService, fieldName: String, gson: Gson = Gson()): String? {
        return runCatching {
            when (fieldName) {
                "userId" -> gson.toJson(data.userId)
                "sessionUser" -> gson.toJson(data.sessionUser)
                "eventCalendar" -> gson.toJson(data.eventCalendar)
                "eventsRange" -> gson.toJson(data.eventsRange)
                "ranking" -> gson.toJson(data.ranking)
                "classMembers" -> gson.toJson(data.classMembers)
                "profile" -> gson.toJson(data.profile)
                "visits" -> gson.toJson(data.visits)
                "marksDate" -> gson.toJson(data.marksDate)
                "marksSubject" -> gson.toJson(data.marksSubject)
                "homeworks" -> gson.toJson(data.homeworks)
                "mealBalance" -> gson.toJson(data.mealBalance)
                "schoolInfo" -> gson.toJson(data.schoolInfo)
                "personData" -> gson.toJson(data.personData)
                "daysBalanceInfo" -> gson.toJson(data.daysBalanceInfo)
                "mealsMenuComplexes" -> gson.toJson(data.mealsMenuComplexes)
                "subjectRanking" -> gson.toJson(data.subjectRanking)
                "govExams" -> gson.toJson(data.govExams)
                "avatars" -> gson.toJson(data.avatars)
                "notifications" -> gson.toJson(data.notifications)
                "subjectsList" -> gson.toJson(data.subjectsList)
                "parallelCurriculum" -> data.parallelCurriculum?.let { gson.toJson(it) }
                "periodsSchedules" -> gson.toJson(data.periodsSchedules)
                else -> null
            }
        }.getOrNull()
    }

    fun saveField(
        prefs: CachePrefs,
        data: DataService,
        fieldName: String,
        gson: Gson = Gson(),
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val serialized = serializeField(data, fieldName, gson) ?: return
        prefs.save(
            fieldName to serialized,
            KEY_AGE to nowMillis,
            KEY_SCHEMA_VERSION to SCHEMA_VERSION
        )
    }

    fun loadAll(
        data: DataService,
        get: (String) -> String,
        gson: Gson = Gson(),
    ): Boolean {
        return runCatching {
            val userIdRaw = get("userId").takeIf { it.isNotBlank() } ?: return false
            val sessionUserRaw = get("sessionUser").takeIf { it.isNotBlank() } ?: return false
            val profileRaw = get("profile").takeIf { it.isNotBlank() } ?: return false
            val eventsRaw = get("eventCalendar").takeIf { it.isNotBlank() } ?: return false
            val rangeRaw = get("eventsRange").takeIf { it.isNotBlank() } ?: return false
            val marksDateRaw = get("marksDate").takeIf { it.isNotBlank() } ?: return false
            val marksSubjectRaw = get("marksSubject").takeIf { it.isNotBlank() } ?: return false
            val homeworksRaw = get("homeworks").takeIf { it.isNotBlank() } ?: return false

            val parsedUserId = gson.fromJson(userIdRaw, ProfilesId::class.java) ?: return false
            val parsedSessionUser = gson.fromJson(sessionUserRaw, SessionUser::class.java) ?: return false
            val parsedProfile = gson.fromJson(profileRaw, ProfileResponse::class.java) ?: return false
            val parsedEvents: List<Event> = gson.fromJson(eventsRaw, listEventType) ?: return false
            val parsedRange: List<Long> = gson.fromJson(rangeRaw, listLongType) ?: return false
            val parsedMarksDate = gson.fromJson(marksDateRaw, MarkListDate::class.java) ?: return false
            val parsedMarksSubject: List<MarkListSubjectItem> =
                gson.fromJson(marksSubjectRaw, listMarksSubjectType) ?: return false
            val parsedHomeworks: List<Homework> =
                gson.fromJson(homeworksRaw, listHomeworksType) ?: return false

            // Required fields validated — commit atomically
            data.userId = parsedUserId
            data.hasUserId = true
            data.sessionUser = parsedSessionUser
            data.hasSessionUser = true
            data.profile = parsedProfile
            if (data.currentProfile !in parsedProfile.children.indices) {
                data.currentProfile = 0
            }
            data.hasProfile = true
            data.eventCalendar = parsedEvents
            data.eventsRange = parsedRange
            data.hasEventCalendar = true
            data.marksDate = parsedMarksDate
            data.hasMarksDate = true
            data.marksSubject = parsedMarksSubject
            data.hasMarksSubject = true
            data.homeworks = parsedHomeworks
            data.hasHomeworks = true

            // Optional core & MES fields
            get("ranking").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { gson.fromJson<List<RankingMember>>(raw, listRankingType) }
                    .getOrNull()?.let { data.ranking = it }
            }
            data.hasRanking = true

            get("classMembers").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { gson.fromJson<List<ClassMember>>(raw, listClassMembersType) }
                    .getOrNull()?.let { data.classMembers = it }
            }
            data.hasClassMembers = true

            get("subjectRanking").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { gson.fromJson<List<SubjectRanking>>(raw, listSubjectRankingType) }
                    .getOrNull()?.let { data.subjectRanking = it }
            }
            data.hasSubjectRanking = true

            get("schoolInfo").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { gson.fromJson(raw, SchoolInfo::class.java) }
                    .getOrNull()?.let { data.schoolInfo = it }
            }
            data.hasSchoolInfo = true

            get("personData").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { gson.fromJson(raw, PersonData::class.java) }
                    .getOrNull()?.let { data.personData = it }
            }
            data.hasPersonData = true

            get("govExams").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { gson.fromJson(raw, GovExamsResponse::class.java) }
                    .getOrNull()?.let { data.govExams = it }
            }
            data.hasGovExams = true

            get("avatars").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { gson.fromJson<List<Avatar>>(raw, listAvatarsType) }
                    .getOrNull()?.let { data.avatars = it }
            }
            data.hasAvatars = true

            get("visits").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { gson.fromJson(raw, VisitsResponse::class.java) }
                    .getOrNull()?.let { data.visits = it }
            }
            data.hasVisits = true

            if (data.subsystem == Diary.MES) {
                get("mealBalance").takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { gson.fromJson(raw, MealBalance::class.java) }
                        .getOrNull()?.let {
                            data.mealBalance = it
                            data.contractId = it.clientId.contractId
                        }
                }
                data.hasMealBalance = true

                get("daysBalanceInfo").takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { gson.fromJson(raw, DaysBalanceInfo::class.java) }
                        .getOrNull()?.let { data.daysBalanceInfo = it }
                }
                data.hasDaysBalanceInfo = true

                get("mealsMenuComplexes").takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { gson.fromJson(raw, MealsMenuComplexes::class.java) }
                        .getOrNull()?.let { data.mealsMenuComplexes = it }
                }
                data.hasMealsMenuComplexes = true
            }

            // Optional extended fields
            get("notifications").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { gson.fromJson<List<NotificationItem>>(raw, listNotificationsType) }
                    .getOrNull()?.let { data.notifications = it }
            }
            data.hasNotifications = true

            get("subjectsList").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { gson.fromJson<List<SubjectListItem>>(raw, listSubjectsType) }
                    .getOrNull()?.let { data.subjectsList = it }
            }
            data.hasSubjectsList = true

            get("parallelCurriculum").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { gson.fromJson(raw, ParallelCurriculum::class.java) }
                    .getOrNull()?.let { data.parallelCurriculum = it }
            }
            data.hasParallelCurriculum = true

            get("periodsSchedules").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { gson.fromJson<List<PeriodScheduleItem>>(raw, listPeriodsType) }
                    .getOrNull()?.let { data.periodsSchedules = it }
            }
            data.hasPeriodsSchedules = true

            data.notifyDataChanged()
            true
        }.getOrDefault(false)
    }
}
