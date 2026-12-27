package com.gojo.assistant

object SafetyGate {
    private val sensitive = Regex("\\b(bank|banking|upi|payment|pay now|otp|one time password|password|passcode|cvv|credit card|debit card|net banking|pin)\\b", RegexOption.IGNORE_CASE)

    fun isSensitive(text: String): Boolean = sensitive.containsMatchIn(text)

    fun allowCommand(command: String): Boolean = !isSensitive(command)
}
