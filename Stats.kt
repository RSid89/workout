package com.workouttv.shared

import java.time.LocalDate

data class Suggestion(val weightLb: Int?, val reason: String)

data class WeightPoint(val date: LocalDate, val weightLb: Int)

object Stats {

    fun log(session: SessionLog?, exerciseId: String): ExerciseLog? = session?.exercises?.get(exerciseId)

    fun isDone(ex: Exercise, block: Block, log: ExerciseLog?): Boolean {
        if (log == null) return false
        return if (ex.timed) log.done else log.done || log.sets.size >= block.rounds
    }

    /** Hit the goal = every round logged with at least the bottom of the rep range. */
    fun hitGoal(ex: Exercise, block: Block, log: ExerciseLog?): Boolean {
        if (log == null) return false
        if (ex.timed) return log.done
        val min = ex.repsMin ?: return log.sets.size >= block.rounds
        return log.sets.size >= block.rounds && log.sets.all { (it.reps ?: 0) >= min }
    }

    /** "10, 9, 9 @ 30 lb", "Done", "1 of 3", "—" */
    fun actualText(ex: Exercise, block: Block, log: ExerciseLog?): String {
        if (log == null) return "—"
        if (ex.timed) return if (log.done) "Done" + (log.minutes?.let { " · $it min" } ?: "") else "—"
        if (log.sets.isEmpty()) return if (log.done) "Done" else "—"
        val reps = log.sets.joinToString(", ") { it.reps?.toString() ?: "?" }
        val weights = log.sets.mapNotNull { it.weightLb }.distinct()
        val w = when {
            weights.isEmpty() -> ""
            weights.size == 1 -> " @ ${weights[0]} lb"
            else -> " @ ${weights.joinToString("/")} lb"
        }
        return reps + w
    }

    fun roundsText(block: Block, log: ExerciseLog?): String =
        "Round ${minOf((log?.sets?.size ?: 0), block.rounds)} of ${block.rounds}"

    fun itemsDone(workout: Workout, session: SessionLog?): Int =
        workout.blocks.sumOf { b -> b.exercises.count { isDone(it, b, log(session, it.id)) } }

    fun itemsTotal(workout: Workout): Int = workout.blocks.sumOf { it.exercises.size }

    /** Most recent earlier log of this exercise with at least one set. */
    fun lastLog(state: AppState, exerciseId: String, before: LocalDate): Pair<LocalDate, ExerciseLog>? =
        state.sessions.values
            .filter { it.date < before.toString() }
            .sortedByDescending { it.date }
            .firstNotNullOfOrNull { s ->
                s.exercises[exerciseId]?.takeIf { it.sets.isNotEmpty() }?.let { LocalDate.parse(s.date) to it }
            }

    /** Double progression with the 10 lb steps the dumbbells allow. */
    fun suggest(program: Program, state: AppState, ex: Exercise, block: Block, date: LocalDate): Suggestion {
        if (ex.fixedLb != null) {
            val last = lastLog(state, ex.id, date)?.second
            return if (last != null && hitTop(ex, block, last))
                Suggestion(ex.fixedLb, "Top of range last time: slow the lowering to 3 s or add a 1 s pause")
            else Suggestion(ex.fixedLb, "Fixed weight")
        }
        if (!ex.adjustable) return Suggestion(null, "")
        val steps = program.dumbbellStepsLb.sorted()
        val last = lastLog(state, ex.id, date)
            ?: return Suggestion(ex.defaultLb, if (ex.defaultLb != null) "Starting weight" else "Pick a starting weight")
        val lastW = last.second.sets.mapNotNull { it.weightLb }.maxOrNull()
            ?: return Suggestion(ex.defaultLb, "Pick a starting weight")
        return if (hitTop(ex, block, last.second)) {
            val next = steps.firstOrNull { it > lastW }
            if (next != null) Suggestion(next, "Hit the top of the range last time: move up to $next lb")
            else Suggestion(lastW, "Maxed out: slow the lowering or add a pause")
        } else Suggestion(lastW, "Same as last time: aim for the top of the range")
    }

    private fun hitTop(ex: Exercise, block: Block, log: ExerciseLog): Boolean {
        val top = ex.repsMax ?: ex.repsMin ?: return false
        return log.sets.size >= block.rounds && log.sets.all { (it.reps ?: 0) >= top }
    }

    /** Consecutive scheduled workouts finished, counting back from today. Rest days don't count or break it. */
    fun streak(program: Program, state: AppState, today: LocalDate): Int {
        val start = Schedule.parseDate(state.startDate)
        var d = today
        var n = 0
        repeat(400) {
            if (d < Schedule.mondayOf(start)) return n
            val plan = Schedule.planFor(program, start, d)
            if (plan.isWorkout) {
                val done = state.sessions[d.toString()]?.finished == true
                if (done) n++ else if (d != today) return n
            }
            d = d.minusDays(1)
        }
        return n
    }

    /** Workouts finished in the current 3-week cycle vs scheduled. */
    fun cycleProgress(program: Program, state: AppState, today: LocalDate): Pair<Int, Int> {
        val start = Schedule.parseDate(state.startDate)
        val plan = Schedule.planFor(program, start, today)
        val cycleMonday = Schedule.mondayOf(today).minusWeeks((plan.week - 1).toLong())
        var done = 0
        var total = 0
        for (i in 0 until program.cycleWeeks * 7) {
            val d = cycleMonday.plusDays(i.toLong())
            if (Schedule.planFor(program, start, d).isWorkout) {
                total++
                if (state.sessions[d.toString()]?.finished == true) done++
            }
        }
        return done to total
    }

    /** Share of logged strength exercises that hit their goal, as 0..100, or null with no data. */
    fun goalHitRate(program: Program, state: AppState): Int? {
        var hit = 0
        var total = 0
        for (s in state.sessions.values) {
            val w = program.workout(s.planId) ?: continue
            for (b in w.blocks) for (e in b.exercises) {
                if (e.timed) continue
                val l = s.exercises[e.id] ?: continue
                if (l.sets.isEmpty()) continue
                total++
                if (hitGoal(e, b, l)) hit++
            }
        }
        return if (total == 0) null else Math.round(hit * 100f / total)
    }

    fun weightHistory(state: AppState, exerciseId: String): List<WeightPoint> =
        state.sessions.values.sortedBy { it.date }.mapNotNull { s ->
            s.exercises[exerciseId]?.sets?.mapNotNull { it.weightLb }?.maxOrNull()
                ?.let { WeightPoint(LocalDate.parse(s.date), it) }
        }
}
