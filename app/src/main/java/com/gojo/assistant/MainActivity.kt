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
    private val imageRequest = 42
    private var displayedImage: android.net.Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE, android.view.WindowManager.LayoutParams.FLAG_SECURE)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        startService(Intent(this, GojoMcpServer::class.java))
        binding.sendButton.setOnClickListener { runCommand(binding.commandInput.text.toString()) }
        binding.micButton.setOnClickListener { requestOneShotSpeech() }
        binding.wakeButton.setOnClickListener { binding.statusText.text = "Wake word unavailable: no Vosk runtime or wake model is installed." }
        binding.overlayButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName")))
        }
        binding.imageButton.setOnClickListener { selectChatImage() }
        binding.imagePreview.setOnClickListener { openFullImage() }
        binding.settingsButton.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        binding.eyeView.setOnLongClickListener {
            binding.eyeView.hollowPurple = !binding.eyeView.hollowPurple
            binding.statusText.text = if (binding.eyeView.hollowPurple) "Limitless visual mode enabled." else "Limitless visual mode disabled."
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
        val result = FastPathRouter(this).execute(text)
        val normalized = VoiceTextNormalizer.normalize(text)
        if (normalized == "limitless on") binding.eyeView.hollowPurple = true
        if (normalized == "limitless off") binding.eyeView.hollowPurple = false
        binding.statusText.text = result
        binding.chatHistory.append("\n\nYou: $text\nGOJO: $result")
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

    private fun selectChatImage() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        try {
            startActivityForResult(intent, imageRequest)
        } catch (error: android.content.ActivityNotFoundException) {
            Toast.makeText(this, "No image picker is available: ${error.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun openFullImage() {
        val uri = displayedImage ?: return
        startActivity(Intent(this, ImageViewerActivity::class.java).setData(uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    @Deprecated("One-shot speech and SAF result callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        if (requestCode == speechRequest) {
            val text = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (text.isNotBlank()) runCommand(text)
        } else if (requestCode == imageRequest) {
            val uri = data?.data ?: return
            displayedImage = uri
            binding.imagePreview.setImageURI(uri)
            binding.imagePreview.visibility = android.view.View.VISIBLE
            binding.chatHistory.append("\n\nImage attached locally. Tap preview to zoom; no upload or analysis is performed.")
        }
    }
}
