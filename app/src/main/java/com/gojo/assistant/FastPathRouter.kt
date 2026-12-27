package com.gojo.assistant

import android.content.Context
import android.content.Intent
import android.net.Uri

class FastPathRouter(private val context: Context) {
    fun execute(raw: String): String {
        val command = VoiceTextNormalizer.normalize(raw)
        if (!SafetyGate.allowCommand(command)) return "Blocked by SafetyGate: sensitive credential or payment-related command."
        if (command == "limitless on") return "Limitless visual mode enabled."
        if (command == "limitless off") return "Limitless visual mode disabled."
        if (command == "status") return "GOJO is active. Screen reading is local; no cloud request was made."
        if (command == "stop") return "Stopped this command. No background speech recognition is running."
        if (command == "press back" || command == "back") {
            val done = GojoAccessibilityService.instance?.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK) == true
            return if (done) "Back action sent." else "Enable GOJO Screen Reader in Accessibility settings first."
        }
        if (command == "press home" || command == "home") {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return "Home opened."
        }
        if (command.startsWith("youtube me ") || command.startsWith("youtube ")) {
            val query = command.removePrefix("youtube me ").removePrefix("youtube ").removePrefix("play ")
                .removeSuffix(" play").trim()
            if (query.isBlank()) return "Say a search query after YouTube."
            openUrl("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
            return "Opened YouTube search. Playback is not automated."
        }
        if (command.startsWith("open url ")) {
            val url = command.removePrefix("open url ").trim()
            if (!url.startsWith("https://") && !url.startsWith("http://")) return "Only HTTP or HTTPS URLs are accepted."
            openUrl(url)
            return "Opened URL in the default browser."
        }
        if (command.startsWith("browser search ")) {
            val query = command.removePrefix("browser search ").trim()
            if (query.isBlank()) return "Search text is empty."
            openUrl("https://www.google.com/search?q=${Uri.encode(query)}")
            return "Opened browser search."
        }
        if (command.startsWith("open ")) {
            val appName = command.removePrefix("open ").trim()
            val launchIntent = context.packageManager.getInstalledApplications(0)
                .firstOrNull { context.packageManager.getApplicationLabel(it).toString().equals(appName, ignoreCase = true) }
                ?.let { context.packageManager.getLaunchIntentForPackage(it.packageName) }
            if (launchIntent != null) {
                context.startActivity(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return "Opened $appName."
            }
        }
        if (command == "screen") {
            return GojoAccessibilityService.instance?.readVisibleTree()
                ?: "Enable GOJO Screen Reader in Accessibility settings first."
        }
        return "Command not available in this build. Try status, screen, open <app>, open url <https://...>, browser search <text>, YouTube <query>, limitless on/off, back, or home."
    }

    private fun openUrl(url: String) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
