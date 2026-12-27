package com.gojo.assistant

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.ArrayAdapter
import android.widget.Toast
import com.gojo.assistant.databinding.ActivitySettingsBinding
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class SettingsActivity : Activity() {
    private lateinit var binding: ActivitySettingsBinding
    private val executor = Executors.newSingleThreadExecutor()
    private val providers = listOf("Groq", "Google Gemini", "OpenRouter", "Custom OpenAI-Compatible")
    private val prefs by lazy { getSharedPreferences("gojo_settings", Context.MODE_PRIVATE) }
    private val importRequest = 71

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.providerSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, providers)
        val selectedProvider = prefs.getString("provider", providers[0]) ?: providers[0]
        binding.providerSpinner.setSelection(providers.indexOf(selectedProvider).coerceAtLeast(0))
        binding.baseUrl.setText(prefs.getString("base_url", ""))
        binding.chatModel.setText(prefs.getString("chat_model", ""))
        binding.visionModel.setText(prefs.getString("vision_model", ""))
        binding.ttsUrl.setText(prefs.getString("tts_url", ""))
        binding.saveButton.setOnClickListener { saveSettings() }
        binding.testButton.setOnClickListener { testConnection() }
        binding.regenerateToken.setOnClickListener {
            val token = BridgeAuth.regenerate(this)
            binding.bridgeToken.text = "MCP bearer token (keep private): $token"
        }
        binding.importModelZip.setOnClickListener { selectModelZip() }
        binding.bridgeToken.text = "MCP bearer token (keep private): ${BridgeAuth.get(this)}"
        renderPermissions()
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun sanitizeBaseUrl(value: String): String = value.trim().removeSurrounding("\"").removeSurrounding("'").trimEnd('/')

    private fun saveSettings() {
        val base = sanitizeBaseUrl(binding.baseUrl.text.toString())
        val ttsUrl = sanitizeBaseUrl(binding.ttsUrl.text.toString())
        if (base.isNotEmpty() && !base.startsWith("https://")) {
            binding.baseUrl.error = "HTTPS endpoint required"
            return
        }
        if (ttsUrl.isNotEmpty() && !ttsUrl.startsWith("https://")) {
            binding.ttsUrl.error = "HTTPS endpoint required"
            return
        }
        prefs.edit()
            .putString("provider", binding.providerSpinner.selectedItem.toString())
            .putString("base_url", base)
            .putString("chat_model", binding.chatModel.text.toString().trim())
            .putString("vision_model", binding.visionModel.text.toString().trim())
            .putString("tts_url", ttsUrl)
            .apply()
        val apiKey = binding.apiKey.text.toString()
        val ttsKey = binding.ttsKey.text.toString()
        val whisperKey = binding.whisperKey.text.toString()
        if (apiKey.isNotBlank()) SecurePrefs.saveApiKey(this, apiKey)
        if (ttsKey.isNotBlank()) SecurePrefs.saveSecret(this, "cloud_tts_key", ttsKey)
        if (whisperKey.isNotBlank()) SecurePrefs.saveSecret(this, "groq_whisper_key", whisperKey)
        binding.apiKey.text.clear()
        binding.ttsKey.text.clear()
        binding.whisperKey.text.clear()
        Toast.makeText(this, "Settings saved; supplied keys encrypted locally.", Toast.LENGTH_SHORT).show()
    }

    private fun testConnection() {
        val base = sanitizeBaseUrl(binding.baseUrl.text.toString())
        val key = binding.apiKey.text.toString().ifBlank { runCatching { SecurePrefs.readApiKey(this) }.getOrNull().orEmpty() }
        if (!base.startsWith("https://") || key.isBlank()) {
            binding.permissionsText.text = "Enter HTTPS base URL and API key, then save or test."
            return
        }
        binding.testButton.isEnabled = false
        binding.permissionsText.text = "Testing chat and configured vision model IDs against the provider..."
        val chatModel = binding.chatModel.text.toString().trim()
        val visionModel = binding.visionModel.text.toString().trim()
        executor.execute {
            val chat = checkModel(base, key, chatModel)
            val vision = checkModel(base, key, visionModel)
            runOnUiThread {
                binding.testButton.isEnabled = true
                binding.permissionsText.text = "Chat: $chat\nVision model chat endpoint: $vision (model availability only; no image inference)"
            }
        }
    }

    private fun checkModel(base: String, key: String, model: String): String {
        if (model.isBlank()) return "not tested: model ID is empty"
        val started = System.currentTimeMillis()
        var connection: HttpURLConnection? = null
        return try {
            connection = URL("$base/chat/completions").openConnection() as HttpURLConnection
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Authorization", "Bearer $key")
            connection.setRequestProperty("Content-Type", "application/json")
            val payload = JSONObject()
                .put("model", model)
                .put("messages", org.json.JSONArray().put(JSONObject().put("role", "user").put("content", "Reply OK")))
                .put("max_tokens", 8).toString()
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val detail = stream?.bufferedReader()?.use { it.readText().take(240) }.orEmpty()
            "HTTP $code in ${System.currentTimeMillis() - started}ms${if (detail.isNotBlank()) ": $detail" else ""}"
        } catch (error: Exception) {
            "error after ${System.currentTimeMillis() - started}ms: ${error.message ?: error.javaClass.simpleName}"
        } finally {
            connection?.disconnect()
        }
    }

    private fun selectModelZip() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/zip"
        }
        try {
            startActivityForResult(intent, importRequest)
        } catch (error: android.content.ActivityNotFoundException) {
            binding.modelImportStatus.text = "No file picker is available: ${error.message}"
        }
    }

    @Deprecated("Storage Access Framework result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != importRequest || resultCode != RESULT_OK) return
        val uri: Uri = data?.data ?: run {
            binding.modelImportStatus.text = "No ZIP file was selected."
            return
        }
        binding.importModelZip.isEnabled = false
        binding.modelImportStatus.text = "Safely extracting selected ZIP..."
        executor.execute {
            val result = runCatching { OfflineModelStore.importZip(contentResolver, uri, filesDir) }
            runOnUiThread {
                binding.importModelZip.isEnabled = true
                binding.modelImportStatus.text = result.fold({ it }, { "Import failed: ${it.message ?: it.javaClass.simpleName}" })
            }
        }
    }

    private fun renderPermissions() {
        val accessibility = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)?.contains(packageName) == true
        val overlay = Settings.canDrawOverlays(this)
        val battery = (getSystemService(POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName)
        binding.permissionsText.text = "Permissions (actual status)\nAccessibility: ${state(accessibility)}\nOverlay: ${state(overlay)}\nMicrophone: one-shot external speech UI\nScreen share: not implemented\nBattery exemption: ${state(battery)}\nAndroid 9 microphone access may be unavailable while another app owns it."
    }

    private fun state(enabled: Boolean) = if (enabled) "GRANTED" else "NOT GRANTED"
}
