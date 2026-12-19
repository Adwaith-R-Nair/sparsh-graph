package app.sparsh.graph.core.log

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A student's practice record: one line per task ("find the highest point", "find the nucleus"), right or not,
 * and how long it took. Pure Kotlin, so the report maths is unit tested; [ProgressStore] keeps it on the phone.
 */
object Progress {

    data class Attempt(val epochMs: Long, val student: String, val activity: String, val task: String, val correct: Boolean, val seconds: Int, val tries: Int)

    data class Summary(val activity: String, val tasks: Int, val correctFirstTry: Int, val correct: Int, val avgSeconds: Int)

    fun encode(a: Attempt): String = listOf(a.epochMs, a.student, a.activity, a.task, if (a.correct) 1 else 0, a.seconds, a.tries)
        .joinToString("\t") { it.toString().replace('\t', ' ').replace('\n', ' ') }

    fun decode(line: String): Attempt? {
        val f = line.split('\t')
        if (f.size < 7) return null
        return runCatching { Attempt(f[0].toLong(), f[1], f[2], f[3], f[4] == "1", f[5].toInt(), f[6].toInt()) }.getOrNull()
    }

    fun summarise(all: List<Attempt>): List<Summary> = all.groupBy { it.activity }.map { (act, xs) ->
        Summary(act, xs.size, xs.count { it.correct && it.tries == 1 }, xs.count { it.correct }, if (xs.isEmpty()) 0 else xs.sumOf { it.seconds } / xs.size)
    }.sortedBy { it.activity }

    /** A plain table a teacher can paste into a register or a report, or open as a spreadsheet. */
    fun csv(all: List<Attempt>): String {
        val day = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ENGLISH)
        return buildString {
            appendLine("date,student,activity,task,correct,tries,seconds")
            all.forEach { a -> appendLine(listOf(day.format(Date(a.epochMs)), a.student, a.activity, a.task, if (a.correct) "yes" else "no", a.tries, a.seconds).joinToString(",") { "\"" + it.toString().replace("\"", "'") + "\"" }) }
        }
    }

    /** One spoken or shared sentence per activity: "Animal cell: 6 of 8 found, 5 at the first try, 14 seconds on average." */
    fun sentence(s: Summary): String = "${s.activity}: ${s.correct} of ${s.tasks} found, ${s.correctFirstTry} at the first try, ${s.avgSeconds} seconds on average."
}
