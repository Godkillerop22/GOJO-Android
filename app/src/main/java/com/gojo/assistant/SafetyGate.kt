package com.gojo.assistant

object SafetyGate {
    private val sensitive = Regex(
        "\\b(bank(?:ing)?|upi|payment|pay now|otp|one[ -]?time password|password|passcode|pass phrase|cvv|cvc|credit(?: card)?|debit(?: card)?|net ?banking|pin|atm|transaction|transfer(?: money)?|wallet|paytm|phonepe|gpay|bhim|ifsc|card number|security code|account number)\\b" +
            "|\\b(ओटीपी|पासवर्ड|पिन|बैंक|बैंकिंग|यूपीआई|भुगतान|खाता संख्या)\\b",
        RegexOption.IGNORE_CASE
    )

    fun isSensitive(text: String): Boolean = sensitive.containsMatchIn(text)

    fun allowCommand(command: String): Boolean = !isSensitive(command)

    fun screenBlocked(vararg visibleText: String?): Boolean = visibleText.any { !it.isNullOrBlank() && isSensitive(it) }
}
