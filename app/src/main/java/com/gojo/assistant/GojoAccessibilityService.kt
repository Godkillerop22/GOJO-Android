package com.gojo.assistant

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class GojoAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() { instance = this }
    override fun onInterrupt() = Unit
    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    fun readVisibleTree(): String {
        val root = rootInActiveWindow ?: return "No active accessibility window."
        val collected = ArrayList<String>(64)
        var blocked = false
        fun visit(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 12 || collected.size >= 150 || blocked) return
            val line = buildString {
                val text = node.text?.toString()?.trim().orEmpty()
                val desc = node.contentDescription?.toString()?.trim().orEmpty()
                if (text.isNotEmpty()) append("text=").append(text.take(160)).append(' ')
                if (desc.isNotEmpty()) append("desc=").append(desc.take(120)).append(' ')
                if (node.isClickable) append("clickable ")
                if (node.isFocusable) append("focusable ")
                node.viewIdResourceName?.let { append("id=").append(it.take(100)).append(' ') }
                val bounds = Rect()
                node.getBoundsInScreen(bounds)
                if (!bounds.isEmpty) append("bounds=[${bounds.left},${bounds.top},${bounds.right},${bounds.bottom}]")
            }.trim()
            if (line.isNotEmpty()) {
                if (SafetyGate.isSensitive(line)) {
                    blocked = true
                    collected.clear()
                    return
                }
                collected += line
            }
            for (index in 0 until node.childCount) visit(node.getChild(index), depth + 1)
        }
        visit(root, 0)
        return if (blocked) "Screen reading blocked: sensitive banking or credential content detected." else collected.joinToString("\n").ifBlank { "No readable screen content." }
    }

    companion object {
        @Volatile var instance: GojoAccessibilityService? = null
            private set
    }
}
