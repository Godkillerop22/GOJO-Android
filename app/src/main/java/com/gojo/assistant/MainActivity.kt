package com.gojo.assistant

import android.app.Activity
import android.app.ActivityManager
import android.content.Intent
import android.os.BatteryManager
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Toast
import com.gojo.assistant.databinding.ActivityMainBinding

class MainActivity : Activity() {
    private lateinit var binding: ActivityMainBinding
    private val speechRequest = 41

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE, android.view.WindowManager.LayoutParams.FLAG_SECURE)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        startService(Intent(this, GojoMcpServer::class.java))
        binding.sendButton.setOnClickListener { runCommand(binding.commandInput.text.toString()) }
        binding.micButton.setOnClickListener { requestOneShotSpeech() }
        binding.wakeButton.setOnClickListener { binding.statusText.text = "Wake word unavailable: no always-on recognizer or wake model is bundled." }
        binding.overlayButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName")))
        }
        binding.settingsButton.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        binding.eyeView.setOnLongClickListener {
            binding.eyeView.limitless = !binding.eyeView.limitless
            binding.statusText.text = if (binding.eyeView.limitless) "Limitless visual mode enabled." else "Limitless visual mode disabled."
            true
        }
    }

    override fun onResume() {
        super.onResume()
        updateSystemStrip()
    }

    private fun updateSystemStrip() {
        val memory = ActivityManager.MemoryInfo()
        (getSystemService(ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(memory)
        val freeRam = memory.availMem / (1024 * 1024)
        val stat = StatFs(Environment.getDataDirectory().path)
        val freeStorage = stat.availableBytes / (1024 * 1024 * 1024)
        val battery = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val temperature = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)?.div(10f) ?: -1f
        val accessibilityOn = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)?.contains(packageName) == true
        val mcpState = if (GojoMcpServer.isListening) "ON" else "OFF"
        binding.systemStrip.text = "RAM ${freeRam}MB | Storage ${freeStorage}GB | Battery ${level}% | ${temperature}°C | TREE | VOICE: ONE-SHOT | MCP $mcpState"
        if (!accessibilityOn) binding.statusText.text = "Enable Screen Reader in Android Accessibility settings to read the current screen."
    }

    private fun runCommand(text: String) {
        if (text.isBlank()) return
        binding.statusText.text = FastPathRouter(this).execute(text)
        binding.commandInput.text.clear()
    }

    private fun requestOneShotSpeech() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak one command")
        }
        try {
            startActivityForResult(intent, speechRequest)
        } catch (_: android.content.ActivityNotFoundException) {
            Toast.makeText(this, "No speech recognition service is available.", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("One-shot recognition result callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == speechRequest && resultCode == RESULT_OK) {
            val text = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (text.isNotBlank()) runCommand(text)
        }
    }
}
