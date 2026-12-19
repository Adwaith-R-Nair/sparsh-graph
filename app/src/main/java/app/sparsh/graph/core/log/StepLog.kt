package app.sparsh.graph.core.log

/** One thing the app did, in order: a question asked, an answer spoken, a number refused. */
data class Step(val n: Int, val tMs: Long, val source: String, val action: String, val detail: String = "")

/** A short in-memory record of the app's own steps, shown on the Diagnostics screen. */
class StepLog(private val capacity: Int = 200) {
    private val steps = ArrayDeque<Step>()
    private var n = 0
    /** Called with every new step; the app uses it to copy steps to the system log for testing. */
    @Volatile var onAdd: ((Step) -> Unit)? = null

    @Synchronized
    fun add(tMs: Long, source: String, action: String, detail: String = "") {
        if (steps.size == capacity) steps.removeFirst()
        val st = Step(++n, tMs, source, action, detail)
        steps.addLast(st)
        onAdd?.invoke(st)
    }

    @Synchronized
    fun all(): List<Step> = steps.toList()

    @Synchronized
    fun lines(): List<String> = steps.map { "#${it.n} ${it.source}: ${it.action}" + if (it.detail.isEmpty()) "" else " (${it.detail})" }
}
