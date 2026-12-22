package org.bxkr.octodiary.models.localevents

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.bxkr.octodiary.get
import org.bxkr.octodiary.mainPrefs
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.save
import java.util.UUID

data class PersonalEvent(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val date: String, // yyyy-MM-dd
    val startTime: String, // HH:mm
    val endTime: String, // HH:mm
    val place: String = "",
    val description: String = "",
) {
    fun toScheduleEvent(): Event = Event(
        absenceReasonId = null,
        activities = null,
        address = null,
        attendances = null,
        authorId = "local",
        authorName = null,
        buildingId = null,
        buildingName = null,
        cancelled = false,
        cityBuildingName = null,
        classUnitIds = null,
        classUnitName = null,
        comment = null,
        commentCount = null,
        comments = null,
        conferenceLink = null,
        contactEmail = null,
        contactName = null,
        contactPhone = null,
        control = null,
        courseLessonType = null,
        createdAt = null,
        description = description.ifBlank { null },
        eszFieldId = null,
        externalActivitiesType = null,
        finishAt = "${date}T${endTime}:00+03:00",
        formatName = null,
        groupId = null,
        groupName = null,
        healthStatus = null,
        homework = null,
        id = id.hashCode().toLong(),
        isAllDay = false,
        isMetagroup = null,
        isMissedLesson = null,
        journalFill = null,
        lessonEducationType = null,
        lessonName = null,
        lessonTheme = null,
        lessonType = null,
        linkToJoin = null,
        marks = null,
        materials = null,
        needDocument = null,
        nonattendanceReasonId = null,
        outdoor = null,
        place = place.ifBlank { null },
        placeComment = null,
        placeLatitude = null,
        placeLongitude = null,
        placeName = null,
        registrationEndAt = null,
        registrationStartAt = null,
        replaced = null,
        replacedTeacherId = null,
        roomName = null,
        roomNumber = place.ifBlank { null },
        source = "EVENTS",
        sourceId = id,
        startAt = "${date}T${startTime}:00+03:00",
        studentCount = null,
        subjectId = null,
        subjectName = title,
        title = title,
        type = null,
        types = null,
        updatedAt = null,
        url = null,
        visibleFakeGroup = null
    )
}

object LocalEventsStore {
    private const val PREF_KEY = "local_personal_events"
    private val gson = Gson()

    fun parseList(json: String?): List<PersonalEvent> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val type = object : TypeToken<List<PersonalEvent>>() {}.type
            gson.fromJson<List<PersonalEvent>>(json, type) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun toJson(events: List<PersonalEvent>): String = gson.toJson(events)

    fun load(context: Context): List<PersonalEvent> =
        parseList(context.mainPrefs.get<String>(PREF_KEY))

    fun saveAll(context: Context, events: List<PersonalEvent>) {
        context.mainPrefs.save(PREF_KEY to toJson(events))
    }

    fun addOrUpdate(context: Context, event: PersonalEvent): List<PersonalEvent> {
        val current = load(context).filterNot { it.id == event.id } + event
        saveAll(context, current)
        return current
    }

    fun delete(context: Context, id: String): List<PersonalEvent> {
        val current = load(context).filterNot { it.id == id }
        saveAll(context, current)
        return current
    }
}
