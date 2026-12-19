package app.sparsh.graph.core.ai

import java.util.Locale

/**
 * Sparsh Shield's offline check: does this message look like the frauds that target older people in India
 * (OTP and PIN requests, fake KYC, "digital arrest", lottery and refund bait, threats of disconnection)?
 * Works with no network. It warns; it never blocks or deletes anything.
 */
object ScamRules {

    data class Verdict(val suspicious: Boolean, val score: Int, val reasons: List<String>)

    private class Sign(val reason: String, val weight: Int, val words: List<String>)

    private val signs = listOf(
        Sign("asks for an OTP or PIN", 3, listOf("otp", "one time password", "upi pin", "atm pin", "cvv", "ओटीपी", "पिन बताएं", "पिन बताइए", "पिन शेयर")),
        Sign("threatens arrest or police action", 4, listOf("digital arrest", "arrest warrant", "cbi", "narcotics", "customs department", "cyber police", "गिरफ्तार", "गिरफ़्तार", "पुलिस केस")),
        Sign("says an account will be blocked", 2, listOf("account will be blocked", "account blocked", "account suspended", "kyc expired", "update your kyc", "kyc update", "pan not linked", "खाता बंद", "केवाईसी")),
        Sign("promises a prize or refund", 2, listOf("you have won", "lottery", "lucky draw", "cashback of", "refund of", "claim your", "jackpot", "इनाम", "लॉटरी", "जीत लिए")),
        Sign("threatens to cut a service", 2, listOf("electricity will be disconnected", "power will be cut", "connection will be disconnected", "bijli", "बिजली काट", "कनेक्शन काट", "काट दिया जाएगा", "कट जाएगा", "बंद कर दिया जाएगा")),
        Sign("pushes you to act at once", 1, listOf("urgent", "immediately", "within 24 hours", "today only", "last warning", "तुरंत", "अभी")),
        Sign("has a link to tap", 1, listOf("http://", "https://", "bit.ly", "tinyurl", ".apk", "click here", "click the link", "लिंक पर क्लिक")),
        Sign("asks you to install an app or share your screen", 2, listOf("anydesk", "teamviewer", "quicksupport", "screen share", "install this app")),
    )

    /** Two signs together, or one strong one with any other, is enough to warn. */
    fun check(text: String): Verdict {
        val t = text.lowercase(Locale.ROOT)
        val hit = signs.filter { s -> s.words.any { t.contains(it) } }
        val score = hit.sumOf { it.weight }
        return Verdict(suspicious = score >= 4 || (hit.size >= 2 && score >= 3), score = score, reasons = hit.map { it.reason })
    }

    /** What Sparsh says when a message looks like a scam. */
    fun warning(v: Verdict): Pair<String, String> {
        val why = v.reasons.take(2).joinToString(" and ")
        return Pair(
            "सावधान! यह संदेश धोखाधड़ी जैसा लगता है। किसी को OTP या PIN मत बताइए, किसी लिंक पर मत दबाइए।",
            "Careful. This message looks like a scam: it $why. Never share an OTP or PIN, and do not tap its link.")
    }

    /** UPI apps whose payment screens Sparsh reads aloud before the PIN is entered. */
    val upiApps = setOf(
        "com.phonepe.app", "net.one97.paytm", "com.google.android.apps.nbu.paisa.user", "in.org.npci.upiapp",
        "in.amazon.mShop.android.shopping", "com.dreamplug.androidapp", "com.mobikwik_new")

    /** The amount on a payment screen, as printed ("₹500", "₹ 1,250.00"), or null. */
    fun amount(text: String): String? =
        Regex("₹\\s?[0-9][0-9,]*(?:\\.[0-9]{1,2})?").find(text)?.value?.replace(" ", "")
}
