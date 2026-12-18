package app.sparsh.graph.core.gate

/** Why axis numbers are not being spoken for a graph. Shown on screen in words. */
enum class GateReason(val en: String, val hi: String) {
    PRACTICE_SHAPE("this is a practice shape with no numbers", "यह अभ्यास का आकार है, इसमें संख्याएँ नहीं हैं"),
    NO_AXES("no axes were found in the photo", "फ़ोटो में अक्ष नहीं मिले"),
    TOO_FEW_TICKS("too few axis numbers could be read", "अक्ष की बहुत कम संख्याएँ पढ़ी जा सकीं"),
    TICKS_INCONSISTENT("the axis numbers that were read do not agree with each other", "पढ़ी गई संख्याएँ आपस में मेल नहीं खातीं"),
    NOT_CONFIRMED("a teacher has not confirmed the numbers yet", "शिक्षक ने अभी संख्याओं की पुष्टि नहीं की है")
}
