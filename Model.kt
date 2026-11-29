package com.workouttv.shared

import kotlinx.serialization.Serializable

/* ---------- The plan (loaded from assets/program.json) ---------- */

@Serializable
data class Program(
    val name: String,
    /** First day of the program (yyyy-MM-dd). The week containing it is Week 1. */
    val startDate: String,
    val cycleWeeks: Int,
    /** Day name (MONDAY..SUNDAY) -> plan id for week 1, week 2, week 3... */
    val schedule: Map<String, List<String>>,
    val workouts: List<Workout>,
    val restDays: List<RestDay>,
    /** Weights available on the adjustable dumbbells. */
    val dumbbellStepsLb: List<Int>,
    val notes: List<String> = emptyList(),
) {
    fun workout(id: String): Workout? = workouts.firstOrNull { it.id == id }
    fun rest(id: String): RestDay? = restDays.firstOrNull { it.id == id }
    fun planName(id: String): String = workout(id)?.name ?: rest(id)?.name ?: id
    fun findExercise(exerciseId: String): Pair<Block, Exercise>? {
        for (w in workouts) for (b in w.blocks) for (e in b.exercises) if (e.id == exerciseId) return b to e
        return null
    }
}

@Serializable
data class Workout(
    val id: String,
    val name: String,
    val subtitle: String,
    val focus: String,
    val minutes: Int = 45,
    val blocks: List<Block>,
) {
    val exercises: List<Exercise> get() = blocks.flatMap { it.exercises }
}

@Serializable
data class Block(
    val id: String,
    val title: String,
    val rounds: Int = 1,
    val rest: String? = null,
    val exercises: List<Exercise>,
) {
    /** "3 rounds · rest 60–75 s" / "8 min" */
    val meta: String
        get() {
            val timed = exercises.singleOrNull()?.minutes
            if (timed != null) return "$timed min"
            val r = if (rounds == 1) "1 round" else "$rounds rounds"
            return if (rest != null) "$r · rest $rest" else r
        }

    /** Seconds of rest between rounds (lower end of the range). */
    val restSeconds: Int
        get() = rest?.let { Regex("\\d+").find(it)?.value?.toIntOrNull() } ?: 60
}

@Serializable
data class Exercise(
    val id: String,
    val name: String,
    val detail: String = "",
    val repsMin: Int? = null,
    val repsMax: Int? = null,
    val perSide: Boolean = false,
    /** Set for timed items (warm-up, finisher, cooldown). */
    val minutes: Int? = null,
    /** dumbbell | kettlebell | trx | band | bike | bodyweight | mat */
    val equipment: String = "bodyweight",
    /** Suggested first weight for adjustable dumbbells. */
    val defaultLb: Int? = null,
    /** Weight that can't change (the 20 lb kettlebell). */
    val fixedLb: Int? = null,
) {
    val adjustable: Boolean get() = equipment == "dumbbell"
    val timed: Boolean get() = minutes != null

    fun repsText(): String {
        val r = when {
            repsMin == null -> ""
            repsMax == null || repsMax == repsMin -> "$repsMin"
            else -> "$repsMin–$repsMax"
        }
        return if (perSide && r.isNotEmpty()) "$r / side" else r
    }

    fun goalText(rounds: Int): String = when {
        timed -> "$minutes min"
        rounds > 1 -> "$rounds × ${repsText()}"
        else -> repsText()
    }

    fun equipmentText(): String = when {
        fixedLb != null && equipment == "kettlebell" -> "$fixedLb lb kettlebell"
        fixedLb != null -> "$fixedLb lb"
        equipment == "dumbbell" -> "Dumbbells"
        equipment == "trx" -> "TRX"
        equipment == "band" -> "Band"
        equipment == "bike" -> "Stationary bike"
        equipment == "mat" -> "Mat"
        else -> "Bodyweight"
    }
}

@Serializable
data class RestDay(
    val id: String,
    val name: String,
    val detail: String,
    /** Short label for the week strip. */
    val label: String = "Recovery",
    val minutes: Int,
    /** Optional days never break a streak. */
    val optional: Boolean = true,
    /** walk | mobility | bike */
    val activities: List<String> = listOf("walk"),
)

/* ---------- What actually happened (synced between phone and TV) ---------- */

@Serializable
data class SetLog(
    val reps: Int? = null,
    val weightLb: Int? = null,
)

@Serializable
data class ExerciseLog(
    val sets: List<SetLog> = emptyList(),
    /** For timed items: ticked off. For sets: all rounds logged. */
    val done: Boolean = false,
    val minutes: Int? = null,
    val note: String = "",
)

@Serializable
data class SessionLog(
    val date: String,
    val planId: String,
    val exercises: Map<String, ExerciseLog> = emptyMap(),
    val note: String = "",
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    /** Rest days: walk | mobility | bike */
    val activity: String? = null,
    val minutes: Int? = null,
    val healthSaved: Boolean = false,
    val updatedAt: Long = 0,
) {
    val finished: Boolean get() = finishedAt != null
}

@Serializable
data class AppState(
    val startDate: String,
    val startDateUpdatedAt: Long = 0,
    val sessions: Map<String, SessionLog> = emptyMap(),
)
