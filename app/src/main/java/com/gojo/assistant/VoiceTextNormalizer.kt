package com.gojo.assistant

import java.util.Locale

object VoiceTextNormalizer {
    fun normalize(input: String): String = input.trim().lowercase(Locale.ROOT)
        .replace(Regex("\\b(khol do|kholna|kholo)\\b"), "open")
        .replace(Regex("\\b(chalao|bajao|play karo|play kar)\\b"), "play")
        .replace(Regex("\\b(karo|kar do|please)\\b"), "")
        .replace(Regex("\\s+"), " ").trim()
}
