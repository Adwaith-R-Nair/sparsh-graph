package app.sparsh.graph

import android.content.Context
import app.sparsh.graph.core.log.Progress
import java.io.File

/** The practice record, kept in the app's private files on the phone. Nothing is uploaded. */
object ProgressStore {
    private lateinit var file: File
    private lateinit var prefs: android.content.SharedPreferences

    fun init(context: Context) {
        file = File(context.filesDir, "progress.tsv")
        prefs = context.getSharedPreferences("progress", Context.MODE_PRIVATE)
    }

    /** The name the teacher gave this phone's student; "Student 1" until changed. */
    var student: String
        get() = prefs.getString("student", "Student 1") ?: "Student 1"
        set(v) { prefs.edit().putString("student", v.ifBlank { "Student 1" }).apply() }

    @Synchronized
    fun add(activity: String, task: String, correct: Boolean, seconds: Int, tries: Int) {
        file.appendText(Progress.encode(Progress.Attempt(System.currentTimeMillis(), student, activity, task, correct, seconds, tries)) + "\n")
    }

    @Synchronized
    fun all(): List<Progress.Attempt> = if (!::file.isInitialized || !file.exists()) emptyList() else file.readLines().mapNotNull { Progress.decode(it) }

    @Synchronized
    fun clear() { if (file.exists()) file.delete() }
}
