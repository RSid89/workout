package com.workouttv.shared

import android.content.Context
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

data class DayPlan(
    val date: LocalDate,
    /** 1-based week within the cycle. */
    val week: Int,
    /** 1-based cycle number (cycle 2 = heavier weights or extra reps). */
    val cycle: Int,
    val planId: String,
    val workout: Workout?,
    val rest: RestDay?,
) {
    val title: String get() = workout?.name ?: rest?.name ?: "Rest"
    val isWorkout: Boolean get() = workout != null
}

object Schedule {
    fun mondayOf(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun parseDate(s: String): LocalDate = try { LocalDate.parse(s) } catch (e: Exception) { LocalDate.now() }

    fun planFor(program: Program, startDate: LocalDate, date: LocalDate): DayPlan {
        val weeks = Math.floorDiv(ChronoUnit.DAYS.between(mondayOf(startDate), mondayOf(date)), 7L).toInt()
        val weekIdx = Math.floorMod(weeks, program.cycleWeeks)
        val cycle = Math.floorDiv(weeks, program.cycleWeeks) + 1
        val ids = program.schedule[date.dayOfWeek.name].orEmpty()
        val id = ids.getOrElse(weekIdx) { ids.firstOrNull() ?: "rest" }
        return DayPlan(date, weekIdx + 1, cycle.coerceAtLeast(1), id, program.workout(id), program.rest(id))
    }

    fun weekOf(program: Program, startDate: LocalDate, date: LocalDate): List<DayPlan> {
        val mon = mondayOf(date)
        return (0..6).map { planFor(program, startDate, mon.plusDays(it.toLong())) }
    }
}

object ProgramLoader {
    fun load(context: Context): Program {
        val text = context.assets.open("program.json").bufferedReader().use { it.readText() }
        return Sync.json.decodeFromString(Program.serializer(), text)
    }
}
