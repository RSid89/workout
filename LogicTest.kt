package com.workouttv.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class LogicTest {
    private val program: Program = Sync.json.decodeFromString(
        Program.serializer(), File("src/main/assets/program.json").readText()
    )
    private val start = LocalDate.parse(program.startDate)

    private fun plan(d: String) = Schedule.planFor(program, start, LocalDate.parse(d))

    @Test fun rotationMatchesTheGeminiTable() {
        // Week 1 = week of Mon Nov 23 2026 (start date is Sun Nov 29)
        assertEquals("C", plan("2026-11-29").planId)          // Week 1 Sunday
        assertEquals(1, plan("2026-11-29").week)
        assertEquals("B", plan("2026-12-02").planId)          // Week 2 Wednesday
        assertEquals("C", plan("2026-12-04").planId)          // Week 2 Friday
        assertEquals("A", plan("2026-12-06").planId)          // Week 2 Sunday
        assertEquals("C", plan("2026-12-09").planId)          // Week 3 Wednesday
        assertEquals("A", plan("2026-12-11").planId)          // Week 3 Friday
        assertEquals("B", plan("2026-12-13").planId)          // Week 3 Sunday
        assertEquals("A", plan("2026-12-16").planId)          // Week 4 = new cycle, Week 1 Wednesday
        assertEquals(2, plan("2026-12-16").cycle)
        assertEquals(1, plan("2026-12-16").week)
        assertEquals("walk", plan("2026-12-03").planId)       // Thursday
        assertEquals("mobility", plan("2026-12-05").planId)   // Saturday
        assertEquals("optional", plan("2026-11-30").planId)   // Monday
    }

    @Test fun everyWorkoutHasNineItems() {
        for (w in program.workouts) assertEquals(w.id, 9, Stats.itemsTotal(w))
    }

    @Test fun mergeKeepsNewestSessionAndStartDate() {
        val a = AppState("2026-11-29", 1, mapOf("2026-11-29" to SessionLog("2026-11-29", "C", note = "phone", updatedAt = 20)))
        val b = AppState("2026-11-30", 5, mapOf(
            "2026-11-29" to SessionLog("2026-11-29", "C", note = "old tv", updatedAt = 10),
            "2026-11-26" to SessionLog("2026-11-26", "A", updatedAt = 3),
        ))
        val m = Sync.merge(a, b)
        assertEquals("phone", m.sessions["2026-11-29"]!!.note)
        assertEquals(2, m.sessions.size)
        assertEquals("2026-11-30", m.startDate)
        assertEquals(m, Sync.merge(b, a))
        assertEquals(m, Sync.decode(Sync.encode(m)))
    }

    @Test fun suggestionsUseTenPoundSteps() {
        val (block, ex) = program.findExercise("A_incline_press")!!
        val d1 = LocalDate.parse("2026-12-02")
        val empty = AppState(program.startDate)
        assertNull(Stats.suggest(program, empty, ex, block, d1).weightLb)

        fun state(vararg reps: Int, lb: Int) = AppState(program.startDate, sessions = mapOf(
            "2026-11-25" to SessionLog("2026-11-25", "A", exercises = mapOf(ex.id to ExerciseLog(reps.map { SetLog(it, lb) })))
        ))
        assertEquals(30, Stats.suggest(program, state(10, 10, 10, lb = 20), ex, block, d1).weightLb) // hit top: +10
        assertEquals(20, Stats.suggest(program, state(10, 9, 8, lb = 20), ex, block, d1).weightLb)   // not yet
        assertEquals(50, Stats.suggest(program, state(10, 10, 10, lb = 50), ex, block, d1).weightLb) // maxed

        val (b2, goblet) = program.findExercise("A_goblet_squat")!!
        assertEquals(40, Stats.suggest(program, empty, goblet, b2, d1).weightLb)
        val (b3, kb) = program.findExercise("C_kb_clean_press")!!
        assertEquals(20, Stats.suggest(program, empty, kb, b3, d1).weightLb)
    }

    @Test fun goalsAndStreak() {
        val (block, ex) = program.findExercise("C_bss")!!
        assertTrue(Stats.hitGoal(ex, block, ExerciseLog(listOf(SetLog(8, 10), SetLog(9, 10), SetLog(10, 10)))))
        assertTrue(!Stats.hitGoal(ex, block, ExerciseLog(listOf(SetLog(7, 10), SetLog(9, 10), SetLog(10, 10)))))
        assertEquals("10, 9, 9 @ 10 lb", Stats.actualText(ex, block, ExerciseLog(listOf(SetLog(10, 10), SetLog(9, 10), SetLog(9, 10)))))

        fun fin(d: String, id: String) = d to SessionLog(d, id, finishedAt = 1)
        val st = AppState(program.startDate, sessions = mapOf(fin("2026-11-29", "C"), fin("2026-12-02", "B"), fin("2026-12-04", "C")))
        assertEquals(3, Stats.streak(program, st, LocalDate.parse("2026-12-05")))   // Saturday rest doesn't break it
        assertEquals(3, Stats.streak(program, st, LocalDate.parse("2026-12-06")))   // Sunday not done yet today
        assertEquals(0, Stats.streak(program, st, LocalDate.parse("2026-12-07")))   // missed Sunday
        assertEquals(3 to 9, Stats.cycleProgress(program, st, LocalDate.parse("2026-12-05")))
    }
}
