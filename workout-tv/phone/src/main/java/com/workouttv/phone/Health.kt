package com.workouttv.phone

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.workouttv.shared.SessionLog
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class HealthResult { SAVED, ALREADY_RECORDED, NO_PERMISSION, UNAVAILABLE, FAILED }

/** Writes finished workouts to Health Connect so they appear in Google Health. */
object Health {
    val permissions = setOf(
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
    )

    fun available(context: Context): Boolean =
        HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    suspend fun hasPermissions(context: Context): Boolean {
        if (!available(context)) return false
        return HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions().containsAll(permissions)
    }

    fun exerciseType(activity: String?): Int = when (activity) {
        "walk" -> ExerciseSessionRecord.EXERCISE_TYPE_WALKING
        "mobility" -> ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING
        "bike" -> ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY
        else -> ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING
    }

    /** Best guess at when the session happened, even if it was logged later. */
    fun times(s: SessionLog, plannedMinutes: Int): Pair<Instant, Instant> {
        val zone = ZoneId.systemDefault()
        val date = LocalDate.parse(s.date)
        val fin = s.finishedAt?.let { Instant.ofEpochMilli(it) }
        val finOnDay = fin != null && fin.atZone(zone).toLocalDate() == date
        val end = if (finOnDay) fin!! else date.atTime(18, 0).atZone(zone).toInstant()
        val st = s.startedAt?.let { Instant.ofEpochMilli(it) }
        val mins = st?.let { Duration.between(it, end).toMinutes() }
        val start = if (finOnDay && mins != null && mins in 10..180) st else end.minus(Duration.ofMinutes(plannedMinutes.toLong()))
        return start to end
    }

    suspend fun save(context: Context, s: SessionLog, title: String, plannedMinutes: Int, notes: String?): HealthResult {
        if (!available(context)) return HealthResult.UNAVAILABLE
        return try {
            val client = HealthConnectClient.getOrCreate(context)
            if (!client.permissionController.getGrantedPermissions().containsAll(permissions)) return HealthResult.NO_PERMISSION
            val (start, end) = times(s, plannedMinutes)
            // Fitbit auto-detect may already have recorded this workout: don't add a second copy.
            val existing = client.readRecords(
                ReadRecordsRequest(ExerciseSessionRecord::class, TimeRangeFilter.between(start, end))
            ).records
            if (existing.isNotEmpty()) return HealthResult.ALREADY_RECORDED
            val zone = ZoneId.systemDefault().rules
            client.insertRecords(
                listOf(
                    ExerciseSessionRecord(
                        startTime = start,
                        startZoneOffset = zone.getOffset(start),
                        endTime = end,
                        endZoneOffset = zone.getOffset(end),
                        exerciseType = exerciseType(s.activity),
                        title = title,
                        notes = notes?.takeIf { it.isNotBlank() },
                        metadata = Metadata.manualEntry(),
                    )
                )
            )
            HealthResult.SAVED
        } catch (e: Exception) {
            HealthResult.FAILED
        }
    }
}
