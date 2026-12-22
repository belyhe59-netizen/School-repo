package org.bxkr.octodiary

import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.bxkr.octodiary.components.settings.CommonPrefs
import org.bxkr.octodiary.models.avatar.Avatar
import org.bxkr.octodiary.models.classmembers.ClassMember
import org.bxkr.octodiary.models.classmembers.OctoClassMembers
import org.bxkr.octodiary.models.classranking.RankingMember
import org.bxkr.octodiary.models.curriculum.ParallelCurriculum
import org.bxkr.octodiary.models.curriculum.SubjectListItem
import org.bxkr.octodiary.models.daysbalanceinfo.DaysBalanceInfo
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.models.govexams.GovExamsResponse
import org.bxkr.octodiary.models.lesson2.LessonResponse
import org.bxkr.octodiary.models.mark.MarkInfo
import org.bxkr.octodiary.models.marklistdate.MarkListDate
import org.bxkr.octodiary.models.marklistsubject.MarkListSubjectItem
import org.bxkr.octodiary.models.mealbalance.ClientId
import org.bxkr.octodiary.models.mealbalance.MealBalance
import org.bxkr.octodiary.models.mealbalance.Organization
import org.bxkr.octodiary.models.mealsmenucomplexes.MealsMenuComplexes
import org.bxkr.octodiary.models.notifications.NotificationItem
import org.bxkr.octodiary.models.periods.PeriodScheduleItem
import org.bxkr.octodiary.models.persondata.PersonData
import org.bxkr.octodiary.models.profile.Children
import org.bxkr.octodiary.models.profile.Profile
import org.bxkr.octodiary.models.profile.ProfileResponse
import org.bxkr.octodiary.models.profilesid.ProfilesId
import org.bxkr.octodiary.models.rankingforsubject.RankingForSubject
import org.bxkr.octodiary.models.schoolinfo.Address
import org.bxkr.octodiary.models.schoolinfo.SchoolInfo
import org.bxkr.octodiary.models.sessionuser.SessionUser
import org.bxkr.octodiary.models.subjectranking.SubjectRanking
import org.bxkr.octodiary.models.visits.VisitsResponse
import org.bxkr.octodiary.network.NetworkService
import org.bxkr.octodiary.network.TokenRefreshCoordinator
import org.bxkr.octodiary.network.interfaces.DSchoolAPI
import org.bxkr.octodiary.network.interfaces.MainSchoolAPI
import org.bxkr.octodiary.network.interfaces.SchoolSessionAPI
import org.bxkr.octodiary.network.interfaces.SecondaryAPI
import java.util.Calendar
import java.util.Date

sealed interface DiaryUiState {
    object Idle : DiaryUiState
    data class Loading(val progress: Float = 0f, val stepName: String = "") : DiaryUiState
    data class Ready(val version: Int, val refreshing: Boolean = false) : DiaryUiState
    data class Error(val message: String, val hasCachedFallback: Boolean = false) : DiaryUiState
}

object DataService {
    private fun emptyProfileResponse(): ProfileResponse = ProfileResponse(
        children = emptyList(),
        hash = "",
        profile = Profile(
            birthDate = "",
            contractId = null,
            email = null,
            firstName = "",
            id = 0L,
            lastName = "",
            middleName = null,
            phone = null,
            sex = null,
            snils = null,
            type = "student",
            userId = 0L
        )
    )

    private fun emptyMealBalance(): MealBalance = MealBalance(
        balance = 0,
        clientId = ClientId(contractId = 0L, personId = "", staffId = null),
        foodboxAllowed = false,
        foodboxAvailable = false,
        organization = Organization(address = "", name = "", type = ""),
        preorderAllowed = false
    )

    internal fun emptySchoolInfo(): SchoolInfo = SchoolInfo(
        address = Address(null, null, null),
        branches = emptyList(),
        classroomTeachers = emptyList(),
        email = null,
        id = 0L,
        name = "",
        phone = null,
        principal = null,
        teachers = emptyList(),
        type = null,
        websiteLink = null
    )

    var subsystem: Diary = Diary.MySchool
    var mainSchoolApi: MainSchoolAPI =
        NetworkService.mainSchoolApi(MainSchoolAPI.getBaseUrl(Diary.MySchool))
    var dSchoolApi: DSchoolAPI =
        NetworkService.dSchoolApi(DSchoolAPI.getBaseUrl(Diary.MySchool))
    var secondaryApi: SecondaryAPI =
        NetworkService.secondaryApi(SecondaryAPI.getBaseUrl(Diary.MySchool))
    var schoolSessionApi: SchoolSessionAPI =
        NetworkService.schoolSessionApi(SchoolSessionAPI.getBaseUrl(Diary.MySchool))

    var token: String = ""

    var userId: ProfilesId = ProfilesId()
    var hasUserId: Boolean = false

    var sessionUser: SessionUser = SessionUser("")
    var hasSessionUser: Boolean = false

    var eventCalendar: List<Event> = emptyList()
    var hasEventCalendar: Boolean = false

    var eventsRange: List<Long> = emptyList()

    var ranking: List<RankingMember> = emptyList()
    var hasRanking: Boolean = false

    var classMembers: List<ClassMember> = emptyList()
    var hasClassMembers: Boolean = false

    var subjectRanking: List<SubjectRanking> = emptyList()
    var hasSubjectRanking: Boolean = false

    var profile: ProfileResponse = emptyProfileResponse()
    var hasProfile: Boolean = false

    var visits: VisitsResponse = VisitsResponse(emptyList())
    var hasVisits: Boolean = false

    var marksDate: MarkListDate = MarkListDate(emptyList())
    var hasMarksDate: Boolean = false

    var marksSubject: List<MarkListSubjectItem> = emptyList()
    var hasMarksSubject: Boolean = false

    var homeworks: List<org.bxkr.octodiary.models.homeworks2.Homework> = emptyList()
    var hasHomeworks: Boolean = false

    var mealBalance: MealBalance = emptyMealBalance()
    var hasMealBalance: Boolean = false

    var schoolInfo: SchoolInfo = emptySchoolInfo()
    var hasSchoolInfo: Boolean = false

    var personData: PersonData = PersonData()
    var hasPersonData: Boolean = false

    var daysBalanceInfo: DaysBalanceInfo = DaysBalanceInfo(emptyList(), false)
    var hasDaysBalanceInfo: Boolean = false
    var daysBalanceInfoCompleted: Boolean = false

    var mealsMenuComplexes: MealsMenuComplexes = MealsMenuComplexes()
    var hasMealsMenuComplexes: Boolean = false

    var govExams: GovExamsResponse = GovExamsResponse(emptyList(), "")
    var hasGovExams: Boolean = false

    var avatars: List<Avatar> = emptyList()
    var hasAvatars: Boolean = false

    // Extended MySchool / Gosuslugi features (graceful fallback if unavailable)
    var notifications: List<NotificationItem> = emptyList()
    var hasNotifications: Boolean = false

    var subjectsList: List<SubjectListItem> = emptyList()
    var hasSubjectsList: Boolean = false

    var parallelCurriculum: ParallelCurriculum? = null
    var hasParallelCurriculum: Boolean = false

    var periodsSchedules: List<PeriodScheduleItem> = emptyList()
    var hasPeriodsSchedules: Boolean = false

    var contractId: Long? = null

    val states
        get() =
            listOfNotNull(
                ::hasUserId,
                ::hasSessionUser,
                ::hasEventCalendar,
                ::hasRanking,
                ::hasClassMembers,
                ::hasProfile,
                ::hasVisits,
                ::hasMarksDate,
                ::hasMarksSubject,
                ::hasHomeworks,
                ::hasMealBalance.takeIf { subsystem == Diary.MES },
                ::hasSchoolInfo,
                ::hasPersonData,
                ::hasDaysBalanceInfo.takeIf { subsystem == Diary.MES },
                ::hasMealsMenuComplexes.takeIf { subsystem == Diary.MES },
                ::hasSubjectRanking,
                ::hasGovExams,
                ::hasAvatars,
                ::hasNotifications,
                ::hasSubjectsList,
                ::hasParallelCurriculum,
                ::hasPeriodsSchedules
            )

    val fields
        get() =
            listOfNotNull(
                ::userId,
                ::sessionUser,
                ::eventCalendar,
                ::eventsRange,
                ::ranking,
                ::classMembers,
                ::profile,
                ::visits,
                ::marksDate,
                ::marksSubject,
                ::homeworks,
                ::mealBalance.takeIf { subsystem == Diary.MES },
                ::schoolInfo,
                ::personData,
                ::daysBalanceInfo.takeIf { subsystem == Diary.MES },
                ::mealsMenuComplexes.takeIf { subsystem == Diary.MES },
                ::subjectRanking,
                ::govExams,
                ::avatars
            )

    val mapOfDemoResourceIds = mapOf(
        "userId" to R.raw.demo_user_id,
        "sessionUser" to R.raw.demo_session_user,
        "eventCalendar" to R.raw.demo_event_calendar,
        "eventsRange" to R.raw.demo_events_range,
        "ranking" to R.raw.demo_ranking,
        "classMembers" to R.raw.demo_class_members,
        "profile" to R.raw.demo_profile,
        "visits" to R.raw.demo_visits,
        "marksDate" to R.raw.demo_marks_date,
        "marksSubject" to R.raw.demo_marks_subject,
        "homeworks" to R.raw.demo_homeworks,
        "mealBalance" to R.raw.demo_meal_balance,
        "schoolInfo" to R.raw.demo_school_info,
        "personData" to R.raw.demo_person_data,
        "daysBalanceInfo" to R.raw.demo_days_balance_info,
        "mealsMenuComplexes" to R.raw.demo_meals_menu_complexes,
        "subjectRanking" to R.raw.demo_subject_ranking,
        "govExams" to R.raw.demo_gov_exams,
        "avatars" to R.raw.demo_avatars
    )

    val loadedEverything = mutableStateOf(false)
    val loadError = mutableStateOf<String?>(null)
    val isRefreshing = mutableStateOf(false)
    val refreshGeneration = mutableStateOf(0)
    val dataVersion = mutableIntStateOf(0)

    private val _uiState = MutableStateFlow<DiaryUiState>(DiaryUiState.Idle)
    val uiState: StateFlow<DiaryUiState> = _uiState.asStateFlow()

    private var loadSessionId = 0L

    var tokenExpirationHandler: (() -> Unit)? = null

    var onSingleItemInUpdateAllLoadedHandler: ((name: String, progress: Float) -> Unit)? = null

    var loadingStarted = false

    var currentProfile = 0

    fun configureSession(diary: Diary, accessToken: String) {
        subsystem = diary
        token = sanitizeHttpHeaderToken(accessToken)
        mainSchoolApi = NetworkService.mainSchoolApi(MainSchoolAPI.getBaseUrl(diary))
        dSchoolApi = NetworkService.dSchoolApi(DSchoolAPI.getBaseUrl(diary))
        schoolSessionApi = NetworkService.schoolSessionApi(SchoolSessionAPI.getBaseUrl(diary))
        secondaryApi = NetworkService.secondaryApi(SecondaryAPI.getBaseUrl(diary))
    }

    fun currentChildOrNull(): Children? {
        if (!hasProfile) return null
        val kids = runCatching { profile.children }.getOrNull().orEmpty()
        if (kids.isEmpty()) return null
        val idx = currentProfile.coerceIn(0, kids.lastIndex)
        return kids.getOrNull(idx)
    }

    fun notifyDataChanged() {
        val nextVersion = dataVersion.intValue + 1
        dataVersion.intValue = nextVersion
        if (loadedEverything.value) {
            _uiState.value = DiaryUiState.Ready(
                version = nextVersion,
                refreshing = isRefreshing.value
            )
        }
    }

    fun markLoadFinished() {
        loadingStarted = false
        isRefreshing.value = false
        refreshGeneration.value++
        val nextVersion = dataVersion.intValue + 1
        dataVersion.intValue = nextVersion
        val err = loadError.value
        _uiState.value = when {
            loadedEverything.value -> DiaryUiState.Ready(version = nextVersion, refreshing = false)
            !err.isNullOrBlank() -> DiaryUiState.Error(err, hasCachedFallback = hasProfile)
            else -> DiaryUiState.Idle
        }
    }

    fun reset() {
        loadSessionId++
        loadingStarted = false
        isRefreshing.value = false
        loadedEverything.value = false
        loadError.value = null
        token = ""
        userId = ProfilesId()
        hasUserId = false
        sessionUser = SessionUser("")
        hasSessionUser = false
        eventCalendar = emptyList()
        eventsRange = emptyList()
        hasEventCalendar = false
        ranking = emptyList()
        hasRanking = false
        classMembers = emptyList()
        hasClassMembers = false
        subjectRanking = emptyList()
        hasSubjectRanking = false
        profile = emptyProfileResponse()
        hasProfile = false
        visits = VisitsResponse(emptyList())
        hasVisits = false
        marksDate = MarkListDate(emptyList())
        hasMarksDate = false
        marksSubject = emptyList()
        hasMarksSubject = false
        homeworks = emptyList()
        hasHomeworks = false
        mealBalance = emptyMealBalance()
        hasMealBalance = false
        schoolInfo = emptySchoolInfo()
        hasSchoolInfo = false
        personData = PersonData()
        hasPersonData = false
        daysBalanceInfo = DaysBalanceInfo(emptyList(), false)
        hasDaysBalanceInfo = false
        daysBalanceInfoCompleted = false
        mealsMenuComplexes = MealsMenuComplexes()
        hasMealsMenuComplexes = false
        govExams = GovExamsResponse(emptyList(), "")
        hasGovExams = false
        avatars = emptyList()
        hasAvatars = false
        hasNotifications = false
        hasSubjectsList = false
        hasParallelCurriculum = false
        hasPeriodsSchedules = false
        notifications = emptyList()
        subjectsList = emptyList()
        parallelCurriculum = null
        periodsSchedules = emptyList()
        contractId = null
        currentProfile = 0
        dataVersion.intValue++
        _uiState.value = DiaryUiState.Idle
    }

    private fun currentRoleHeader(): String {
        val type = if (hasProfile) {
            runCatching { profile.profile.type.lowercase() }.getOrDefault("")
        } else ""
        return if (type.contains("parent") || type.contains("representative")) {
            NetworkService.MESRole.PARENT
        } else {
            NetworkService.MESRole.STUDENT
        }
    }

    fun updateUserId(onUpdated: () -> Unit) {
        if (token.isBlank()) {
            loadError.value = "Отсутствует токен авторизации"
            markLoadFinished()
            return
        }
        // Best-effort ACL token activation (matches Desktop api.js; never aborts refresh on 403/WAF)
        dSchoolApi.profilesId(token).baseEnqueue(
            errorFunction = { errorBody, httpCode, _ ->
                val detail = runCatching { errorBody.string() }.getOrDefault("").take(160)
                Log.w("DataService", "Best-effort profilesId skipped (HTTP $httpCode): $detail")
                hasUserId = true
                onUpdated()
            },
            noConnectionFunction = { t, _ ->
                Log.w("DataService", "Best-effort profilesId skipped: ${t.message}")
                hasUserId = true
                onUpdated()
            }
        ) { body ->
            if (body.isNotEmpty()) {
                userId = body
            }
            hasUserId = true
            onUpdated()
        }
    }

    fun updateSessionUser(onUpdated: () -> Unit) {
        sessionUser = SessionUser("a")
        hasSessionUser = true
        onUpdated()
    }

    internal fun parseContractId(raw: Any?): Long? {
        val candidate = when (raw) {
            is Long -> raw
            is Number -> raw.toLong()
            is String -> raw.trim().toLongOrNull()
            else -> null
        }
        return candidate?.takeIf { it > 0L }
    }

    internal fun computeWeekBounds(
        anchor: Date,
        weeksBefore: Int = 0,
        weeksAfter: Int = 0,
        weekStartsAlwaysMonday: Boolean = false,
    ): Pair<Date, Date> {
        val cal = Calendar.getInstance().apply { time = anchor }
        val firstDow = if (weekStartsAlwaysMonday) Calendar.MONDAY else cal.firstDayOfWeek
        val currentDow = cal.get(Calendar.DAY_OF_WEEK)
        val diffToStart = (currentDow - firstDow + 7) % 7

        val startCal = (cal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -diffToStart - (weeksBefore.coerceAtLeast(0) * 7))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val totalSpanDays = 6 + ((weeksBefore.coerceAtLeast(0) + weeksAfter.coerceAtLeast(0)) * 7)
        val endCal = (startCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, totalSpanDays)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return startCal.time to endCal.time
    }

    internal fun alternateRoleHeader(primaryRole: String): String =
        if (primaryRole == NetworkService.MESRole.STUDENT) {
            NetworkService.MESRole.PARENT
        } else {
            NetworkService.MESRole.STUDENT
        }

    private fun fetchEventsWithRoleFallback(
        personId: String,
        beginDate: String,
        endDate: String,
        primaryRole: String = currentRoleHeader(),
        allowRoleRetry: Boolean = true,
        onError: (okhttp3.ResponseBody, Int, String?) -> Unit,
        onFailure: (Throwable, String?) -> Unit,
        onSuccess: (List<Event>) -> Unit
    ) {
        secondaryApi.events(
            authHeader = "Bearer $token",
            personIds = personId,
            beginDate = beginDate,
            endDate = endDate,
            expandFields = "homework,marks",
            mesRole = primaryRole,
            accessToken = token
        ).baseEnqueue(
            errorFunction = { errorBody, httpCode, className ->
                if (httpCode == 403 && allowRoleRetry) {
                    val altRole = alternateRoleHeader(primaryRole)
                    Log.w("DataService", "Events HTTP 403 for role=$primaryRole, retrying with role=$altRole")
                    fetchEventsWithRoleFallback(
                        personId = personId,
                        beginDate = beginDate,
                        endDate = endDate,
                        primaryRole = altRole,
                        allowRoleRetry = false,
                        onError = onError,
                        onFailure = onFailure,
                        onSuccess = onSuccess
                    )
                } else {
                    onError(errorBody, httpCode, className)
                }
            },
            noConnectionFunction = onFailure
        ) { body ->
            onSuccess(body.response.orEmpty())
        }
    }

    fun updateEventCalendar(
        weeksBefore: Int = 0,
        weeksAfter: Int = 1,
        weekStartsAlwaysMonday: Boolean = false,
        onUpdated: () -> Unit
    ) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            hasEventCalendar = true
            onUpdated()
            return
        }

        val (startDate, endDate) = computeWeekBounds(
            anchor = Date(),
            weeksBefore = weeksBefore,
            weeksAfter = weeksAfter,
            weekStartsAlwaysMonday = weekStartsAlwaysMonday
        )

        fetchEventsWithRoleFallback(
            personId = child.contingentGuid,
            beginDate = startDate.formatToDay(),
            endDate = endDate.formatToDay(),
            onError = { errorBody, httpCode, className ->
                if (httpCode == 401) {
                    baseErrorFunction(errorBody, httpCode, className)
                } else {
                    Log.w("DataService", "EventCalendar fallback on HTTP $httpCode")
                    hasEventCalendar = true
                    onUpdated()
                }
            },
            onFailure = { t, _ ->
                Log.w("DataService", "EventCalendar network fallback: ${t.message}")
                hasEventCalendar = true
                onUpdated()
            }
        ) { events ->
            eventCalendar = events
            eventsRange = listOf(startDate.time, endDate.time)
            hasEventCalendar = true
            notifyDataChanged()
            onUpdated()
        }
    }

    fun getEventWeek(
        date: Date,
        weekStartsAlwaysMonday: Boolean = false,
        onError: ((String) -> Unit)? = null,
        listener: (events: List<Event>, range: List<Long>) -> Unit
    ) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            onError?.invoke("Профиль ученика еще не загружен")
            return
        }

        val (startDate, endDate) = computeWeekBounds(
            anchor = date,
            weeksBefore = 0,
            weeksAfter = 0,
            weekStartsAlwaysMonday = weekStartsAlwaysMonday
        )

        fetchEventsWithRoleFallback(
            personId = child.contingentGuid,
            beginDate = startDate.formatToDay(),
            endDate = endDate.formatToDay(),
            onError = { errorBody, httpCode, className ->
                if (onError != null) {
                    val raw = runCatching { errorBody.string() }.getOrDefault("")
                    onError(formatPortalHttpError(httpCode, raw))
                } else {
                    baseErrorFunction(errorBody, httpCode, className)
                }
            },
            onFailure = { t, className ->
                if (onError != null) {
                    onError(t.localizedMessage ?: "Ошибка сети")
                } else {
                    baseInternalExceptionFunction(t, className)
                }
            }
        ) { events ->
            listener(events, listOf(startDate.time, endDate.time))
        }
    }

    fun getMarkInfo(markId: Long, errorListener: (String) -> Unit, listener: (MarkInfo) -> Unit) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            errorListener("Профиль ученика не загружен")
            return
        }
        mainSchoolApi.markInfo(
            token,
            markId = markId,
            studentId = child.studentId
        ).baseEnqueue(
            errorFunction = errorListenerForMessage(errorListener),
            noConnectionFunction = { t, _ -> errorListener(t.localizedMessage ?: "Ошибка сети") }
        ) { listener(it) }
    }

    fun updateRanking(onUpdated: () -> Unit) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            ranking = emptyList()
            classMembers = emptyList()
            hasRanking = true
            onUpdated()
            return
        }

        val remaining = java.util.concurrent.atomic.AtomicInteger(2)
        val onPartDone = {
            if (remaining.decrementAndGet() == 0) {
                onUpdated()
            }
        }

        secondaryApi.classRanking(
            token,
            personId = child.contingentGuid,
            date = Date().formatToDay()
        ).baseEnqueue({ _, _, _ ->
            ranking = emptyList()
            hasRanking = true
            onPartDone()
        }, { _, _ ->
            ranking = emptyList()
            hasRanking = true
            onPartDone()
        }) {
            ranking = it
            hasRanking = true
            onPartDone()
        }

        dSchoolApi.classMembers(
            accessToken = token,
            studentId = child.studentId,
            classUnitId = child.classUnitId
        ).baseEnqueue({ _, _, _ ->
            classMembers = emptyList()
            onPartDone()
        }, { _, _ ->
            classMembers = emptyList()
            onPartDone()
        }) {
            classMembers = it
            onPartDone()
        }
    }

    fun updateCustomClassMembers(onUpdated: () -> Unit) {
        if (token.isBlank()) {
            onUpdated()
            return
        }

        mainSchoolApi.pullUserSettingsRaw(token, "od_class_members_assignments")
            .baseEnqueue({ _, _, _ -> onUpdated() }, { _, _ -> onUpdated() }) { unparsed ->
                val parsed = unparsed.fromJson<OctoClassMembers>()
                val assignments = parsed?.assignments
                if (assignments != null) {
                    val assignmentsMap = assignments.associateBy { it.studentId }
                    classMembers = classMembers.map { member ->
                        val assigned = assignmentsMap[member.studentId]
                        if (assigned != null) member.copy(personId = assigned.personId) else member
                    }
                }
                onUpdated()
            }
    }

    fun updateSubjectRanking(onUpdated: () -> Unit) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            subjectRanking = emptyList()
            hasSubjectRanking = true
            onUpdated()
            return
        }

        secondaryApi.subjectRanking(
            token,
            child.contingentGuid,
            Date().formatToDay()
        ).baseEnqueue({ _, _, _ ->
            subjectRanking = emptyList()
            hasSubjectRanking = true
            onUpdated()
        }, { _, _ ->
            subjectRanking = emptyList()
            hasSubjectRanking = true
            onUpdated()
        }) {
            subjectRanking = it
            hasSubjectRanking = true
            onUpdated()
        }
    }

    fun updateProfile(
        context: Context? = null,
        allowForceRefresh: Boolean = true,
        onUpdated: () -> Unit
    ) {
        if (token.isBlank()) {
            loadError.value = "Отсутствует токен авторизации"
            markLoadFinished()
            return
        }

        mainSchoolApi.profile(token).baseEnqueue(
            errorFunction = { errorBody, httpCode, className ->
                if ((httpCode == 401 || httpCode == 403) && allowForceRefresh && context != null) {
                    Log.w("DataService", "Profile HTTP $httpCode, attempting forced token refresh")
                    TokenRefreshCoordinator.refreshIfNeeded(context, force = true) { refreshed ->
                        val nextTok = refreshed?.trim().orEmpty()
                        if (nextTok.isNotBlank()) {
                            token = nextTok
                        }
                        updateUserId {
                            updateProfile(
                                context = null,
                                allowForceRefresh = false,
                                onUpdated = onUpdated
                            )
                        }
                    }
                } else {
                    baseErrorFunction(errorBody, httpCode, className)
                }
            },
            noConnectionFunction = ::baseInternalExceptionFunction
        ) {
            val kids = runCatching { it.children }.getOrNull().orEmpty()
            if (kids.isEmpty()) {
                loadError.value = "В профиле не найдены привязанные ученики"
                markLoadFinished()
            } else {
                profile = it
                if (currentProfile !in kids.indices) currentProfile = 0
                hasProfile = true
                onUpdated()
            }
        }
    }

    fun updateVisits(onUpdated: () -> Unit) {
        val localContractId = contractId
            ?: parseContractId(currentChildOrNull()?.contractId)
            ?: if (hasProfile) parseContractId(runCatching { profile.profile.contractId }.getOrNull()) else null
        if (token.isBlank() || !hasProfile || localContractId == null) {
            visits = VisitsResponse(emptyList())
            hasVisits = true
            onUpdated()
            return
        }
        contractId = localContractId

        mainSchoolApi.visits(
            token,
            localContractId,
            fromDate = Calendar.getInstance().apply {
                time = Date()
                add(Calendar.DAY_OF_YEAR, -61)
            }.time.formatToDay(),
            toDate = Date().formatToDay()
        ).baseEnqueue({ _, _, _ ->
            visits = VisitsResponse(emptyList())
            hasVisits = true
            onUpdated()
        }, { _, _ ->
            visits = VisitsResponse(emptyList())
            hasVisits = true
            onUpdated()
        }) { visitsResponse ->
            val sortedPayload = runCatching { visitsResponse.payload }.getOrNull().orEmpty()
                .sortedByDescending {
                    it.date.parseFromDay().toInstant().toEpochMilli()
                }
            visits = VisitsResponse(payload = sortedPayload)
            hasVisits = true
            notifyDataChanged()
            onUpdated()
        }
    }

    fun updateMarksDate(onUpdated: () -> Unit) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            marksDate = MarkListDate(emptyList())
            hasMarksDate = true
            onUpdated()
            return
        }

        mainSchoolApi.markList(
            token,
            studentId = child.studentId,
            fromDate = Calendar.getInstance().run {
                add(Calendar.WEEK_OF_YEAR, -4)
                time
            }.formatToDay(),
            toDate = Date().formatToDay()
        ).baseEnqueue(
            errorFunction = { errorBody, httpCode, className ->
                if (httpCode == 401) {
                    baseErrorFunction(errorBody, httpCode, className)
                } else {
                    Log.w("DataService", "markList fallback on HTTP $httpCode")
                    hasMarksDate = true
                    onUpdated()
                }
            },
            noConnectionFunction = { t, _ ->
                Log.w("DataService", "markList network fallback: ${t.message}")
                hasMarksDate = true
                onUpdated()
            }
        ) {
            marksDate = MarkListDate(runCatching { it.payload }.getOrNull().orEmpty())
            hasMarksDate = true
            notifyDataChanged()
            onUpdated()
        }
    }

    internal fun mapShortSubjectMarkToFull(
        shortItem: org.bxkr.octodiary.models.marklistsubjectshort.MarkListSubjectItem
    ): MarkListSubjectItem {
        val mappedMarks = runCatching { shortItem.marks }.getOrNull().orEmpty().map { m ->
            org.bxkr.octodiary.models.marklistsubject.Mark(
                comment = m.comment,
                commentExists = m.commentExists,
                controlFormName = m.controlFormName,
                createdAt = m.createdAt,
                criteria = m.criteria,
                date = m.date,
                id = m.id,
                isExam = m.isExam,
                isPoint = m.isPoint,
                originalGradeSystemType = m.originalGradeSystemType,
                pointDate = m.pointDate,
                updatedAt = m.updatedAt,
                value = m.value,
                values = m.values,
                weight = m.weight
            )
        }
        val avgStr = shortItem.average.orEmpty()
        val dynStr = runCatching { shortItem.dynamic }.getOrDefault("")
        val period = org.bxkr.octodiary.models.marklistsubject.Period(
            count = shortItem.count ?: mappedMarks.size,
            dynamic = dynStr,
            end = shortItem.end.orEmpty(),
            endIso = shortItem.end.orEmpty(),
            fixedValue = shortItem.fixedValue,
            marks = mappedMarks,
            start = shortItem.start.orEmpty(),
            startIso = shortItem.start.orEmpty(),
            target = null,
            title = shortItem.period?.takeIf { it.isNotBlank() } ?: "Текущий период",
            value = avgStr
        )
        return MarkListSubjectItem(
            average = avgStr,
            averageByAll = avgStr,
            dynamic = dynStr,
            periods = listOf(period),
            subjectId = shortItem.id,
            subjectName = shortItem.subjectName,
            yearMark = null
        )
    }

    fun updateMarksSubject(onUpdated: () -> Unit) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            marksSubject = emptyList()
            hasMarksSubject = true
            onUpdated()
            return
        }

        mainSchoolApi.subjectMarks(
            token,
            studentId = child.studentId
        ).baseEnqueue(
            errorFunction = { errorBody, httpCode, className ->
                if (httpCode == 401) {
                    baseErrorFunction(errorBody, httpCode, className)
                } else {
                    Log.w("DataService", "subjectMarks HTTP $httpCode, falling back to subjectMarksShort")
                    mainSchoolApi.subjectMarksShort(
                        token,
                        studentId = child.studentId
                    ).baseEnqueue(
                        errorFunction = { _, shortCode, _ ->
                            Log.w("DataService", "subjectMarksShort fallback HTTP $shortCode")
                            hasMarksSubject = true
                            onUpdated()
                        },
                        noConnectionFunction = { _, _ ->
                            hasMarksSubject = true
                            onUpdated()
                        }
                    ) { shortResp ->
                        val converted = runCatching { shortResp.payload }.getOrNull().orEmpty()
                            .map { mapShortSubjectMarkToFull(it) }
                        if (converted.isNotEmpty() || marksSubject.isEmpty()) {
                            marksSubject = converted
                        }
                        hasMarksSubject = true
                        notifyDataChanged()
                        onUpdated()
                    }
                }
            },
            noConnectionFunction = { t, _ ->
                Log.w("DataService", "subjectMarks network fallback: ${t.message}")
                hasMarksSubject = true
                onUpdated()
            }
        ) {
            marksSubject = runCatching { it.payload }.getOrNull().orEmpty()
            hasMarksSubject = true
            notifyDataChanged()
            onUpdated()
        }
    }

    fun updateHomeworks(onUpdated: () -> Unit) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            homeworks = emptyList()
            hasHomeworks = true
            onUpdated()
            return
        }

        val fromWide = Calendar.getInstance().run {
            add(Calendar.DAY_OF_YEAR, -7)
            time
        }.formatToDay()
        val toWide = Calendar.getInstance().run {
            add(Calendar.DAY_OF_YEAR, 14)
            time
        }.formatToDay()

        mainSchoolApi.homeworks(
            token,
            studentId = child.studentId,
            fromDate = fromWide,
            toDate = toWide
        ).baseEnqueue(
            errorFunction = { errorBody, httpCode, className ->
                if (httpCode == 401) {
                    baseErrorFunction(errorBody, httpCode, className)
                } else if (httpCode == 400 || httpCode == 403) {
                    val toNarrow = Calendar.getInstance().run {
                        add(Calendar.DAY_OF_YEAR, 7)
                        time
                    }.formatToDay()
                    Log.w("DataService", "homeworks HTTP $httpCode for wide window, retrying today..+7d")
                    mainSchoolApi.homeworks(
                        token,
                        studentId = child.studentId,
                        fromDate = Date().formatToDay(),
                        toDate = toNarrow
                    ).baseEnqueue(
                        errorFunction = { _, retryCode, _ ->
                            Log.w("DataService", "homeworks narrow retry HTTP $retryCode")
                            hasHomeworks = true
                            onUpdated()
                        },
                        noConnectionFunction = { _, _ ->
                            hasHomeworks = true
                            onUpdated()
                        }
                    ) { retryResp ->
                        homeworks = runCatching { retryResp.payload }.getOrNull().orEmpty()
                        hasHomeworks = true
                        notifyDataChanged()
                        onUpdated()
                    }
                } else {
                    Log.w("DataService", "homeworks fallback on HTTP $httpCode")
                    hasHomeworks = true
                    onUpdated()
                }
            },
            noConnectionFunction = { t, _ ->
                Log.w("DataService", "homeworks network fallback: ${t.message}")
                hasHomeworks = true
                onUpdated()
            }
        ) {
            homeworks = runCatching { it.payload }.getOrNull().orEmpty()
            hasHomeworks = true
            notifyDataChanged()
            onUpdated()
        }
    }

    fun updateMealBalance(onUpdated: () -> Unit) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            mealBalance = emptyMealBalance()
            hasMealBalance = true
            onUpdated()
            return
        }

        mainSchoolApi.mealBalance(
            "Bearer $token",
            token,
            personId = child.contingentGuid
        ).baseEnqueue({ _, httpCode, _ ->
            Log.w("DataService", "mealBalance unavailable (HTTP $httpCode); continuing gracefully")
            if (!hasMealBalance) {
                mealBalance = emptyMealBalance()
            }
            hasMealBalance = true
            onUpdated()
        }, { t, _ ->
            Log.w("DataService", "mealBalance network fallback: ${t.message}")
            if (!hasMealBalance) {
                mealBalance = emptyMealBalance()
            }
            hasMealBalance = true
            onUpdated()
        }) {
            mealBalance = it
            contractId = it.clientId.contractId
            hasMealBalance = true
            onUpdated()
        }
    }

    fun updateSchoolInfo(onUpdated: () -> Unit) {
        val child = currentChildOrNull()
        val schoolId = runCatching { child?.school?.id }.getOrNull()
        if (token.isBlank() || child == null || schoolId == null) {
            hasSchoolInfo = true
            onUpdated()
            return
        }

        mainSchoolApi.schoolInfo(
            token,
            schoolId = schoolId,
            classUnitId = child.classUnitId,
            studentId = child.studentId
        ).baseEnqueue({ _, _, _ ->
            hasSchoolInfo = true
            onUpdated()
        }, { _, _ ->
            hasSchoolInfo = true
            onUpdated()
        }) {
            schoolInfo = it
            hasSchoolInfo = true
            onUpdated()
        }
    }

    fun updatePersonData(onUpdated: () -> Unit) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            personData = PersonData()
            hasPersonData = true
            onUpdated()
            return
        }

        dSchoolApi.personData(
            authHeader = "Bearer $token",
            accessToken = token,
            personId = child.contingentGuid,
            profileId = child.studentId
        ).baseEnqueue({ _, _, _ ->
            personData = PersonData()
            hasPersonData = true
            onUpdated()
        }, { _, _ ->
            personData = PersonData()
            hasPersonData = true
            onUpdated()
        }) {
            personData = it
            hasPersonData = true
            onUpdated()
        }
    }

    fun updateDaysBalanceInfo(onUpdated: () -> Unit) {
        val child = currentChildOrNull()
        daysBalanceInfo = DaysBalanceInfo(emptyList(), false)
        hasDaysBalanceInfo = true
        daysBalanceInfoCompleted = false
        onUpdated()

        if (token.isBlank() || child == null) {
            daysBalanceInfoCompleted = true
            return
        }

        mainSchoolApi.daysBalanceInfo(
            accessToken = token,
            personId = child.contingentGuid,
            from = "${Date().formatToDay()}T00:00:00.000Z",
            withPayments = false,
            limit = 40
        ).baseEnqueue({ _, _, _ ->
            daysBalanceInfoCompleted = true
        }, { _, _ ->
            daysBalanceInfoCompleted = true
        }) {
            daysBalanceInfo = it
            daysBalanceInfoCompleted = true
            notifyDataChanged()
        }
    }

    fun updateMealsMenuComplexes(onUpdated: () -> Unit) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            mealsMenuComplexes = MealsMenuComplexes()
            hasMealsMenuComplexes = true
            onUpdated()
            return
        }

        mainSchoolApi.mealsMenuComplexes(
            accessToken = token,
            personId = child.contingentGuid,
            onDate = Date().formatToDay()
        ).baseEnqueue({ _, _, _ ->
            mealsMenuComplexes = MealsMenuComplexes()
            hasMealsMenuComplexes = true
            onUpdated()
        }, { _, _ ->
            mealsMenuComplexes = MealsMenuComplexes()
            hasMealsMenuComplexes = true
            onUpdated()
        }) {
            mealsMenuComplexes = it
            hasMealsMenuComplexes = true
            onUpdated()
        }
    }

    fun updateGovExams(onUpdated: () -> Unit) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            govExams = GovExamsResponse(emptyList(), "")
            hasGovExams = true
            onUpdated()
            return
        }

        secondaryApi.govExams(
            "Bearer $token",
            child.contingentGuid
        ).baseEnqueue({ _, _, _ ->
            govExams = GovExamsResponse(emptyList(), "")
            hasGovExams = true
            onUpdated()
        }, { _, _ ->
            govExams = GovExamsResponse(emptyList(), "")
            hasGovExams = true
            onUpdated()
        }) {
            govExams = it
            hasGovExams = true
            onUpdated()
        }
    }

    fun updateAvatars(onUpdated: () -> Unit) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            avatars = emptyList()
            hasAvatars = true
            onUpdated()
            return
        }

        secondaryApi.avatars(
            "Bearer $token",
            child.contingentGuid
        ).baseEnqueue({ _, _, _ ->
            avatars = emptyList()
            hasAvatars = true
            onUpdated()
        }, { _, _ ->
            avatars = emptyList()
            hasAvatars = true
            onUpdated()
        }) {
            avatars = it
            hasAvatars = true
            onUpdated()
        }
    }

    fun updateNotifications(onUpdated: () -> Unit) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            notifications = emptyList()
            hasNotifications = true
            onUpdated()
            return
        }

        mainSchoolApi.notifications(
            accessToken = token,
            studentId = child.studentId,
            profileId = child.studentId
        ).baseEnqueue({ _, _, _ ->
            notifications = emptyList()
            hasNotifications = true
            onUpdated()
        }, { _, _ ->
            notifications = emptyList()
            hasNotifications = true
            onUpdated()
        }) {
            notifications = it
            hasNotifications = true
            onUpdated()
        }
    }

    fun updateCurriculum(onUpdated: () -> Unit) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            subjectsList = emptyList()
            parallelCurriculum = null
            hasSubjectsList = true
            hasParallelCurriculum = true
            onUpdated()
            return
        }

        val remaining = java.util.concurrent.atomic.AtomicInteger(2)
        val onPartDone = {
            if (remaining.decrementAndGet() == 0) {
                onUpdated()
            }
        }

        mainSchoolApi.subjectsList(
            accessToken = token,
            studentId = child.studentId,
            profileId = child.studentId
        ).baseEnqueue({ _, _, _ ->
            subjectsList = emptyList()
            hasSubjectsList = true
            onPartDone()
        }, { _, _ ->
            subjectsList = emptyList()
            hasSubjectsList = true
            onPartDone()
        }) { resp ->
            subjectsList = resp.payload.orEmpty()
            hasSubjectsList = true
            onPartDone()
        }

        if (child.parallelCurriculumId > 0) {
            mainSchoolApi.parallelCurriculum(
                accessToken = token,
                programId = child.parallelCurriculumId,
                studentId = child.studentId,
                profileId = child.studentId
            ).baseEnqueue({ _, _, _ ->
                parallelCurriculum = null
                hasParallelCurriculum = true
                onPartDone()
            }, { _, _ ->
                parallelCurriculum = null
                hasParallelCurriculum = true
                onPartDone()
            }) { list ->
                parallelCurriculum = list.firstOrNull()
                hasParallelCurriculum = true
                onPartDone()
            }
        } else {
            parallelCurriculum = null
            hasParallelCurriculum = true
            onPartDone()
        }
    }

    fun updatePeriodsSchedules(onUpdated: () -> Unit) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            periodsSchedules = emptyList()
            hasPeriodsSchedules = true
            onUpdated()
            return
        }

        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        val startYear = if (month >= Calendar.SEPTEMBER) year else year - 1
        val fromDate = "$startYear-09-01"
        val toDate = "${startYear + 1}-06-30"

        mainSchoolApi.periodsSchedules(
            accessToken = token,
            studentId = child.studentId,
            fromDate = fromDate,
            toDate = toDate,
            profileId = child.studentId
        ).baseEnqueue({ _, _, _ ->
            periodsSchedules = emptyList()
            hasPeriodsSchedules = true
            onUpdated()
        }, { _, _ ->
            periodsSchedules = emptyList()
            hasPeriodsSchedules = true
            onUpdated()
        }) {
            periodsSchedules = it
            hasPeriodsSchedules = true
            onUpdated()
        }
    }

    fun getRankingForSubject(
        subjectId: Long,
        errorListener: (String) -> Unit,
        listener: (List<RankingForSubject>) -> Unit,
    ) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            errorListener("Профиль ученика не загружен")
            return
        }

        secondaryApi.rankingForSubject(
            token,
            child.contingentGuid,
            child.classUnitId,
            Date().formatToDay(),
            subjectId
        ).baseEnqueue(
            errorFunction = errorListenerForMessage(errorListener),
            noConnectionFunction = { t, _ -> errorListener(t.localizedMessage ?: "Ошибка сети") }
        ) { listener(it) }
    }

    fun refreshToken(context: Context, onUpdated: () -> Unit) {
        TokenRefreshCoordinator.refreshIfNeeded(context) {
            onUpdated()
        }
    }

    internal fun parseRefreshedToken(raw: String): String? {
        val trimmed = raw.trim().removeSurrounding("\"")
        if (trimmed.isBlank()) return null
        val extracted = if (trimmed.startsWith("{")) {
            runCatching {
                val obj = Gson().fromJson(trimmed, JsonObject::class.java)
                obj?.get("token")?.asString
                    ?: obj?.get("access_token")?.asString
                    ?: obj?.get("jwt")?.asString
            }.getOrNull()
        } else {
            trimmed
        }
        return extracted?.takeIf { isLikelyJwt(it) }
    }

    fun setHomeworkDoneState(
        homeworkId: Long,
        state: Boolean,
        onError: (String) -> Unit = {},
        listener: () -> Unit,
    ) {
        if (token.isBlank()) {
            onError("Отсутствует токен авторизации")
            return
        }

        val call = if (state) {
            mainSchoolApi.doHomework(token, homeworkId)
        } else {
            mainSchoolApi.undoHomework(token, homeworkId)
        }
        call.baseEnqueue(
            errorFunction = { errorBody, httpCode, _ ->
                onError("HTTP $httpCode: ${runCatching { errorBody.string() }.getOrDefault("")}")
            },
            noConnectionFunction = { t, _ ->
                onError(t.localizedMessage ?: "Ошибка сети")
            }
        ) { listener() }
    }

    fun getLessonInfo(
        lessonId: Long,
        errorListener: (String) -> Unit,
        listener: (LessonResponse) -> Unit,
    ) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            errorListener("Профиль ученика не загружен")
            return
        }

        mainSchoolApi.lessonSchedule(
            token,
            lessonId,
            child.studentId
        ).baseEnqueue(
            errorFunction = errorListenerForMessage(errorListener),
            noConnectionFunction = { t, _ -> errorListener(t.localizedMessage ?: "Ошибка сети") }
        ) {
            listener(it.sanitized())
        }
    }

    fun getLaunchUrl(
        homeworkId: Long,
        materialId: String,
        onError: (String) -> Unit = {},
        listener: (String) -> Unit,
    ) {
        if (token.isBlank()) {
            onError("Отсутствует токен авторизации")
            return
        }

        mainSchoolApi.launchMaterial(token, homeworkId, materialId)
            .baseEnqueue(
                errorFunction = { errorBody, httpCode, _ ->
                    val text = runCatching { errorBody.string() }.getOrDefault("")
                    if (httpCode < 400 && text.isNotBlank()) {
                        listener(text)
                    } else {
                        onError("HTTP $httpCode: $text")
                    }
                },
                noConnectionFunction = { t, _ ->
                    onError(t.localizedMessage ?: "Ошибка сети")
                }
            ) { url ->
                listener(url)
            }
    }

    fun getMealsMenuComplexes(
        date: Date,
        onError: (String) -> Unit = {},
        listener: (MealsMenuComplexes) -> Unit,
    ) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            onError("Профиль ученика не загружен")
            return
        }

        mainSchoolApi.mealsMenuComplexes(
            accessToken = token,
            personId = child.contingentGuid,
            onDate = date.formatToDay()
        ).baseEnqueue(
            errorFunction = { errorBody, httpCode, _ ->
                onError("HTTP $httpCode: ${runCatching { errorBody.string() }.getOrDefault("")}")
            },
            noConnectionFunction = { t, _ ->
                onError(t.localizedMessage ?: "Ошибка сети")
            }
        ) {
            listener(it)
        }
    }

    fun getBalanceHistory(
        fromDay: String = Date().formatToDay(),
        onError: (String) -> Unit = {},
        listener: (DaysBalanceInfo) -> Unit,
    ) {
        val child = currentChildOrNull()
        if (token.isBlank() || child == null) {
            onError("Профиль ученика не загружен")
            return
        }

        mainSchoolApi.daysBalanceInfo(
            accessToken = token,
            personId = child.contingentGuid,
            from = "${fromDay}T00:00:00.000Z",
            withPayments = true,
            limit = Int.MAX_VALUE
        ).baseEnqueue(
            errorFunction = { errorBody, httpCode, _ ->
                onError("HTTP $httpCode: ${runCatching { errorBody.string() }.getOrDefault("")}")
            },
            noConnectionFunction = { t, _ ->
                onError(t.localizedMessage ?: "Ошибка сети")
            }
        ) {
            listener(it)
        }
    }

    fun <Model> pushUserSettings(
        path: String,
        content: Model,
        onError: (String) -> Unit = {},
        onUpdated: () -> Unit,
    ) {
        if (token.isBlank()) {
            onError("Отсутствует токен авторизации")
            return
        }

        mainSchoolApi.pushUserSettings(token, path, Gson().toJsonTree(content).asJsonObject)
            .baseEnqueueOrNull(
                { errorBody, _, _ -> onError(runCatching { errorBody.string() }.getOrDefault("")) },
                { throwable, _ -> onError(throwable.message ?: "Network error") }) {
                onUpdated()
            }
    }

    fun updateAll(context: Context? = null) {
        if (loadingStarted) return
        loadingStarted = true
        isRefreshing.value = true
        loadError.value = null
        val sessionId = ++loadSessionId
        val wasAlreadyLoaded = loadedEverything.value
        if (!wasAlreadyLoaded) {
            states.forEach { it.set(false) }
            _uiState.value = DiaryUiState.Loading(0f, "")
        } else {
            _uiState.value = DiaryUiState.Ready(dataVersion.intValue, refreshing = true)
        }

        val expectedKeys = buildSet {
            add("userId")
            add("sessionUser")
            add("profile")
            add("eventCalendar")
            add("eventsRange")
            add("marksDate")
            add("marksSubject")
            add("homeworks")
            add("ranking")
            add("classMembers")
            add("govExams")
            add("subjectRanking")
            add("visits")
            if (subsystem == Diary.MES) {
                add("mealBalance")
                add("daysBalanceInfo")
                add("mealsMenuComplexes")
            }
            add("schoolInfo")
            add("avatars")
            add("personData")
            add("notifications")
            add("subjectsList")
            add("parallelCurriculum")
            add("periodsSchedules")
        }
        val completedKeys = java.util.Collections.synchronizedSet(mutableSetOf<String>())

        val onSingleItemLoad = { name: String ->
            if (sessionId == loadSessionId) {
                completedKeys.add(name)
                val progress = (completedKeys.size.toFloat() / expectedKeys.size.coerceAtLeast(1).toFloat())
                    .coerceIn(0f, 1f)
                if (!loadedEverything.value) {
                    _uiState.value = DiaryUiState.Loading(progress, name)
                }
                onSingleItemInUpdateAllLoadedHandler?.invoke(name, progress)
                if (completedKeys.containsAll(expectedKeys)) {
                    loadedEverything.value = true
                    markLoadFinished()
                }
            }
        }

        val startFetching = {
            if (sessionId == loadSessionId) {
                updateUserId {
                    if (sessionId != loadSessionId) return@updateUserId
                    onSingleItemLoad("userId")
                    updateSessionUser {
                        if (sessionId != loadSessionId) return@updateSessionUser
                        onSingleItemLoad("sessionUser")
                        updateProfile(context = context, allowForceRefresh = true) {
                            if (sessionId != loadSessionId) return@updateProfile
                            onSingleItemLoad("profile")
                            updateEventCalendar(
                                weekStartsAlwaysMonday = context?.mainPrefs?.get(CommonPrefs.weekStartsAlwaysMonday.prefKey)
                                    ?: false
                            ) {
                                onSingleItemLoad("eventCalendar")
                                onSingleItemLoad("eventsRange")
                            }
                            updateMarksDate { onSingleItemLoad("marksDate") }
                            updateMarksSubject { onSingleItemLoad("marksSubject") }
                            updateHomeworks { onSingleItemLoad("homeworks") }
                            updateRanking {
                                onSingleItemLoad("ranking")
                                updateCustomClassMembers {
                                    hasClassMembers = true
                                    onSingleItemLoad("classMembers")
                                }
                            }
                            updateGovExams { onSingleItemLoad("govExams") }
                            updateSubjectRanking { onSingleItemLoad("subjectRanking") }
                            if (subsystem == Diary.MES) {
                                updateMealBalance {
                                    updateVisits { onSingleItemLoad("visits") }
                                    onSingleItemLoad("mealBalance")
                                }
                                updateDaysBalanceInfo { onSingleItemLoad("daysBalanceInfo") }
                                updateMealsMenuComplexes { onSingleItemLoad("mealsMenuComplexes") }
                            } else {
                                updateVisits { onSingleItemLoad("visits") }
                            }
                            updateSchoolInfo { onSingleItemLoad("schoolInfo") }
                            updateAvatars { onSingleItemLoad("avatars") }
                            updatePersonData { onSingleItemLoad("personData") }
                            updateNotifications { onSingleItemLoad("notifications") }
                            updateCurriculum {
                                onSingleItemLoad("subjectsList")
                                onSingleItemLoad("parallelCurriculum")
                            }
                            updatePeriodsSchedules { onSingleItemLoad("periodsSchedules") }
                        }
                    }
                }
            }
        }

        if (context != null) {
            refreshToken(context) { startFetching() }
        } else {
            startFetching()
        }
    }

    fun loadFromCache(get: (String) -> String): Boolean =
        DiaryCacheManager.loadAll(this, get)

    fun Context.loadDemoCache() {
        loadFromCache { key ->
            val resId = mapOfDemoResourceIds[key] ?: return@loadFromCache ""
            resources.openRawResource(resId).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
    }
}
