package app.sparsh.graph.assistant

import app.sparsh.graph.ai.Brains
import app.sparsh.graph.ai.OnDeviceAI
import android.accessibilityservice.AccessibilityButtonController
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import app.sparsh.graph.AppGraph
import app.sparsh.graph.core.ai.PhoneAgent
import app.sparsh.graph.core.ai.ScamRules
import app.sparsh.graph.trace.HapticWords
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Sparsh Assistant: works in every app once the user switches it on in the phone's accessibility settings.
 *
 * - The accessibility button (or shortcut) opens a listening card; the request is carried out here, one checked
 *   step at a time, with each step spoken.
 * - Sparsh Shield: notifications that look like scams are warned about aloud, with no network needed, and UPI
 *   payment screens have their amount read out before the PIN is entered.
 *
 * It never presses anything that pays, sends money, enters a PIN or deletes ([PhoneAgent.check]).
 */
class SparshAssistantService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    /** The items of the last screen read, by number, so a CLICK can find its node. */
    private var nodes: Map<Int, AccessibilityNodeInfo> = emptyMap()
    private var lastWarnedText = ""
    private var lastPaymentRead = 0L
    private var overlay: GuideOverlay? = null

    override fun onServiceConnected() {
        instance = this
        overlay = GuideOverlay(this)
        accessibilityButtonController.registerAccessibilityButtonCallback(object : AccessibilityButtonController.AccessibilityButtonCallback() {
            override fun onClicked(controller: AccessibilityButtonController) = openListener()
        })
        log("assistant", "phone assistant switched on")
    }

    override fun onDestroy() {
        overlay?.hide()
        instance = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onInterrupt() { stop() }

    /** Volume-up twice: repeat the last sentence; hold volume-down: stop speech and any running guide. */
    override fun onKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN && event.action == android.view.KeyEvent.ACTION_DOWN && event.isLongPress) stop()
        return app.sparsh.graph.speech.SpeechKeys.handle(event)
    }

    /** The button: stop whatever is running, or open the listening card. */
    fun openListener() {
        if (job?.isActive == true || overlay?.showing == true) { stop(); speak("रुक गया।", "Stopped."); return }
        buzz(longArrayOf(0, 40))
        startActivity(Intent(this, AssistantActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION))
    }

    fun stop() { overlay?.hide(); job?.cancel(); job = null }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        when (event.eventType) {
            AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED -> {
                if (!shieldOn()) return
                val text = event.text.joinToString(" ").trim()
                if (text.length < 12 || text == lastWarnedText) return
                val v = ScamRules.check(text)
                if (v.suspicious) {
                    lastWarnedText = text
                    val (hi, en) = ScamRules.warning(v)
                    HapticWords.warning(getSystemService(Vibrator::class.java))
                    speak(hi, en)
                    log("shield", "scam warning (${event.packageName})", v.reasons.joinToString())
                }
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (!shieldOn() || event.packageName?.toString() !in ScamRules.upiApps) return
                val now = SystemClock.elapsedRealtime()
                if (now - lastPaymentRead < 8000) return
                val text = readScreen().joinToString(" ") { it.text }
                val amount = ScamRules.amount(text) ?: return
                if (!Regex("(?i)\\bpay\\b|proceed|भुगतान").containsMatchIn(text)) return
                lastPaymentRead = now
                speak("भुगतान स्क्रीन। रकम $amount। PIN डालने से पहले नाम और रकम जाँच लीजिए।",
                    "Payment screen. Amount $amount. Check the name and the amount before you enter your PIN.")
                log("shield", "read a payment screen aloud", amount)
            }
        }
    }

    // ---- Carrying out a spoken request ----

    /** Called by the listening card with what the user said. */
    fun runRequest(heard: String) {
        stop()
        log("voice", "assistant request", heard)
        job = scope.launch {
            delay(400)   // let the listening card close, so the screen read is the user's app
            // Screen text can hold private messages. It goes to the cloud only after the user (or a parent) agreed in
            // Settings; otherwise only an on-device model or the offline rules see it.
            val cloudOk = getSharedPreferences("ai", MODE_PRIVATE).getBoolean(KEY_CLOUD_OK, false)
            if (!OnDeviceAI.nanoReady && !(cloudOk && AppGraph.brain.active)) { runOffline(heard); return@launch }
            val done = ArrayList<PhoneAgent.Done>()
            for (stepNo in 1..PhoneAgent.MAX_STEPS) {
                val screen = readScreen()
                val app = rootInActiveWindow?.packageName?.toString() ?: "unknown"
                val got = withTimeoutOrNull(15_000) {
                    runCatching { Brains.text(allowCloud = cloudOk, system = PhoneAgent.systemPrompt(), user = PhoneAgent.userPrompt(heard, app, screen, done, java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM yyyy, h:mm a", java.util.Locale.ENGLISH)))) }
                        .onFailure { log("agent", "failed", it.message ?: "") }.getOrNull()
                }
                val who = "agent:" + (got?.who ?: "ai")
                val step = got?.text?.let { PhoneAgent.parse(it) }
                if (step == null) { if (stepNo == 1) runOffline(heard) else speak("आगे नहीं बढ़ पाया।", "I could not go further."); return@launch }
                when (val c = PhoneAgent.check(step, screen)) {
                    is PhoneAgent.Checked.Refused -> {
                        log(who, "step refused by the app", c.why)
                        if (c.sayEn.isNotBlank()) speak(c.sayHi, c.sayEn)
                        return@launch
                    }
                    is PhoneAgent.Checked.Ok -> {
                        log(who, "step $stepNo: ${step.action} ${step.target ?: ""} ${step.text}".trim(), step.sayEn)
                        if (step.sayEn.isNotBlank()) speak(step.sayHi.ifBlank { step.sayEn }, step.sayEn)
                        if (step.action == "ANSWER" || step.action == "DONE") return@launch
                        val ok = if (guideOn() && (step.action == "CLICK" || step.action == "TYPE")) {
                            when (guided(step, screen)) {
                                true -> true
                                false -> return@launch          // the user stopped the guide
                                null -> perform(step)           // nothing to guide to: do it directly
                            }
                        } else perform(step)
                        done += PhoneAgent.Done(step.action, (step.target?.let { "#$it " } ?: "") + step.text + if (ok) "" else " (failed)")
                        delay(1600)   // let the app react before reading the screen again
                    }
                }
            }
            speak("कई कदम हो गए। आगे के लिए फिर से पूछिए।", "That took many steps. Ask again to go on.")
        }
    }

    /**
     * "Guide me there": instead of pressing, lead the user's finger to the item and let their double-tap press it.
     * For typing, the text is read out and a double-tap anywhere confirms it. True when done, false when the user
     * stopped, null when the item has no place on the screen to guide to.
     */
    private suspend fun guided(step: PhoneAgent.Step, screen: List<PhoneAgent.Item>): Boolean? {
        val node = nodes[step.target] ?: return null
        val item = screen.firstOrNull { it.id == step.target } ?: return null
        val rect = android.graphics.Rect()
        node.getBoundsInScreen(rect)
        if (rect.isEmpty) return null
        val label = item.text.substringBefore(" · ").take(40)
        val typing = step.action == "TYPE"
        if (typing) speak("मैं लिखूँगा: ${step.text}। पक्का करने के लिए कहीं भी दो बार छूइए, रोकने के लिए दो उँगलियाँ रखिए।",
            "I will type: ${step.text}. Double-tap anywhere to confirm, or touch with two fingers to stop.")
        else speak("$label ढूँढिए। एक उँगली स्क्रीन पर चलाइए; पास आने पर कंपन तेज़ होगा।",
            "Find $label. Move one finger on the screen; the vibration gets faster as you get closer.")
        log("guide", if (typing) "confirm typing" else "guiding to: $label")
        val pressed = kotlinx.coroutines.suspendCancellableCoroutine<Boolean> { cont ->
            overlay?.show(rect, if (typing) "Type: ${step.text}" else label,
                if (typing) "Double-tap anywhere to confirm. Two fingers to stop." else "Double-tap it when you hear its name. Two fingers to stop.",
                confirmAnywhere = typing,
                onPress = { if (cont.isActive) cont.resume(true) {} },
                onCancel = { if (cont.isActive) cont.resume(false) {} })
                ?: run { if (cont.isActive) cont.resume(false) {} }
            cont.invokeOnCancellation { overlay?.hide() }
        }
        if (!pressed) { log("guide", "stopped by the user"); return false }
        log("guide", if (typing) "user confirmed typing" else "user pressed: $label")
        return perform(step)
    }

    private fun guideOn() = getSharedPreferences("ai", MODE_PRIVATE).getBoolean(KEY_GUIDE, true)

    private fun runOffline(heard: String) {
        when (PhoneAgent.offlineAction(heard)) {
            "BACK" -> { performGlobalAction(GLOBAL_ACTION_BACK); speak("पीछे गया।", "Went back.") }
            "HOME" -> { performGlobalAction(GLOBAL_ACTION_HOME); speak("होम स्क्रीन।", "Home screen.") }
            "NOTIFICATIONS" -> { performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS); speak("सूचनाएँ खुल गईं।", "Notifications are open.") }
            "SCAM_CHECK" -> {
                val v = ScamRules.check(readScreen().joinToString(" ") { it.text })
                if (v.suspicious) { val (hi, en) = ScamRules.warning(v); HapticWords.warning(getSystemService(Vibrator::class.java)); speak(hi, en) }
                else speak("मुझे इसमें धोखाधड़ी के आम संकेत नहीं मिले, फिर भी OTP या PIN किसी को मत बताइए।",
                    "I found no common signs of a scam here. Still, never share an OTP or PIN.")
            }
            "READ" -> {
                val text = PhoneAgent.readAloud(readScreen())
                speak("", if (text.isBlank()) "I could not read anything on this screen." else text)
            }
            else -> speak("इसके लिए इंटरनेट और ऑनलाइन AI चाहिए। बिना इंटरनेट: स्क्रीन पढ़ो, पीछे, होम, या धोखा जाँचो कहिए।",
                "That needs the internet and the online AI. Offline, say: read the screen, back, home, or check for a scam.")
        }
        log("agent:rules", "offline request", heard)
    }

    private fun perform(step: PhoneAgent.Step): Boolean = when (step.action) {
        "CLICK" -> nodes[step.target]?.let { clickNode(it) } ?: false
        "TYPE" -> nodes[step.target]?.let { n ->
            n.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, android.os.Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, step.text)
            })
        } ?: false
        "SCROLL_DOWN" -> scroll(forward = true)
        "SCROLL_UP" -> scroll(forward = false)
        "BACK" -> performGlobalAction(GLOBAL_ACTION_BACK)
        "HOME" -> performGlobalAction(GLOBAL_ACTION_HOME)
        "NOTIFICATIONS" -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
        "OPEN_APP" -> openApp(step.text)
        else -> false
    }

    private fun clickNode(n: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = n
        while (cur != null) {
            if (cur.isClickable) return cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            cur = cur.parent
        }
        return false
    }

    private fun scroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val stack = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        while (stack.isNotEmpty()) {
            val n = stack.removeFirst()
            if (n.isScrollable) return n.performAction(if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
            for (i in 0 until n.childCount) n.getChild(i)?.let { stack.add(it) }
        }
        return false
    }

    private fun openApp(name: String): Boolean {
        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, 0)
        val want = name.trim().lowercase()
        val hit = apps.firstOrNull { it.loadLabel(pm).toString().lowercase() == want }
            ?: apps.firstOrNull { it.loadLabel(pm).toString().lowercase().contains(want) }
            ?: return false
        val i = pm.getLaunchIntentForPackage(hit.activityInfo.packageName) ?: return false
        startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    /** The current screen as numbered items, and the node behind each number. Visible text only. */
    fun readScreen(): List<PhoneAgent.Item> {
        val root = rootInActiveWindow ?: return emptyList<PhoneAgent.Item>().also { nodes = emptyMap() }
        val items = ArrayList<PhoneAgent.Item>()
        val map = HashMap<Int, AccessibilityNodeInfo>()
        fun walk(n: AccessibilityNodeInfo, depth: Int) {
            if (depth > 40 || items.size >= 150 || !n.isVisibleToUser) return
            val label = listOfNotNull(n.text?.toString(), n.contentDescription?.toString(), n.hintText?.toString())
                .map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(" · ")
            if (label.isNotEmpty() || n.isEditable) {
                val id = items.size + 1
                val cls = n.className?.toString().orEmpty()
                val role = when {
                    n.isEditable -> "field"
                    cls.endsWith("Button") || cls.endsWith("ImageButton") -> "button"
                    n.isCheckable -> "switch"
                    n.isClickable -> "item"
                    else -> "text"
                }
                items += PhoneAgent.Item(id, label.ifEmpty { "(empty field)" }, role, n.isClickable || hasClickableParent(n), n.isEditable)
                map[id] = n
            }
            for (i in 0 until n.childCount) n.getChild(i)?.let { walk(it, depth + 1) }
        }
        walk(root, 0)
        nodes = map
        return items
    }

    private fun hasClickableParent(n: AccessibilityNodeInfo): Boolean {
        var p = n.parent; var k = 0
        while (p != null && k < 4) { if (p.isClickable) return true; p = p.parent; k++ }
        return false
    }

    private fun shieldOn() = getSharedPreferences("ai", MODE_PRIVATE).getBoolean(KEY_SHIELD, true)

    private fun speak(hi: String, en: String) = AppGraph.speech.speak(hi, en)

    private fun log(source: String, action: String, detail: String = "") =
        AppGraph.steps.add(SystemClock.uptimeMillis(), source, action, detail)

    private fun buzz(pattern: LongArray) {
        val v = getSystemService(Vibrator::class.java) ?: return
        v.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    companion object {
        const val KEY_SHIELD = "shield_on"
        const val KEY_GUIDE = "guide_finger"
        /** The user's (or a parent's) agreement that screen text may be sent to the online AI. Off until given. */
        const val KEY_CLOUD_OK = "assistant_cloud_ok"
        /** The running service, when the user has switched it on. */
        @Volatile var instance: SparshAssistantService? = null
            private set
    }
}
