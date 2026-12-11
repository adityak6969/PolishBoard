package com.polishboard.ime.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.RadioButton
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.polishboard.ime.data.DownloadState
import com.polishboard.ime.data.KeyboardPreferences
import com.polishboard.ime.data.ModelCatalog
import com.polishboard.ime.data.ModelDownloadManager
import com.polishboard.ime.data.ThemeMode
import com.polishboard.ime.databinding.ActivityMainBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: KeyboardPreferences
    private lateinit var downloader: ModelDownloadManager
    private var downloadJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = KeyboardPreferences(this)
        downloader = ModelDownloadManager(this)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 101)
        }

        binding.btnEnableIme.setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        binding.btnSelectIme.setOnClickListener {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }

        setupModelSelector()
        setupPreferences()
        refreshModelStatus()
    }

    private fun setupModelSelector() {
        ModelCatalog.models.forEach { spec ->
            val rb = RadioButton(this).apply {
                text = "${spec.displayName}\n${spec.description}"
                tag = spec.id
                isChecked = spec.id == prefs.activeModelId
            }
            binding.rgModels.addView(rb)
        }

        binding.rgModels.setOnCheckedChangeListener { group, checkedId ->
            val rb = group.findViewById<RadioButton>(checkedId) ?: return@setOnCheckedChangeListener
            prefs.activeModelId = rb.tag as String
            refreshModelStatus()
        }

        binding.btnDownloadModel.setOnClickListener {
            if (downloadJob?.isActive == true) {
                downloader.cancel()
                downloadJob?.cancel()
                binding.btnDownloadModel.text = "Download Selected Offline Model"
                binding.pbDownload.visibility = View.GONE
                return@setOnClickListener
            }

            val spec = ModelCatalog.getById(prefs.activeModelId)
            binding.pbDownload.visibility = View.VISIBLE
            binding.pbDownload.progress = 0
            binding.btnDownloadModel.text = "Cancel Download"

            downloadJob = lifecycleScope.launch {
                downloader.downloadModel(spec).collect { state ->
                    when (state) {
                        is DownloadState.Progress -> {
                            binding.pbDownload.progress = state.percent
                            val mbDone = state.bytesDownloaded / (1024 * 1024)
                            val mbTotal = state.totalBytes / (1024 * 1024)
                            binding.tvModelStatus.text = "Downloading: $mbDone / $mbTotal MB (${state.percent}%)"
                        }
                        is DownloadState.Completed -> {
                            binding.pbDownload.visibility = View.GONE
                            binding.btnDownloadModel.text = "Download Selected Offline Model"
                            refreshModelStatus()
                        }
                        is DownloadState.Error -> {
                            binding.pbDownload.visibility = View.GONE
                            binding.btnDownloadModel.text = "Retry Download"
                            binding.tvModelStatus.text = "Error: ${state.message}"
                        }
                    }
                }
            }
        }
    }

    private fun refreshModelStatus() {
        val spec = ModelCatalog.getById(prefs.activeModelId)
        val ready = ModelCatalog.isModelDownloaded(this, spec)
        binding.tvModelStatus.text = if (ready) {
            "Ready offline: ${spec.displayName} (stored locally)"
        } else {
            "Not downloaded yet (~${spec.approximateSizeMb} MB). Wi-Fi recommended."
        }
    }

    private fun setupPreferences() {
        binding.swAutocorrect.isChecked = prefs.autocorrectEnabled
        binding.swAutocorrect.setOnCheckedChangeListener { _, v -> prefs.autocorrectEnabled = v }

        binding.swAutoCaps.isChecked = prefs.autoCapsEnabled
        binding.swAutoCaps.setOnCheckedChangeListener { _, v -> prefs.autoCapsEnabled = v }

        binding.swVibrate.isChecked = prefs.vibrateOnKey
        binding.swVibrate.setOnCheckedChangeListener { _, v -> prefs.vibrateOnKey = v }

        when (prefs.themeMode) {
            ThemeMode.SYSTEM -> binding.rbThemeSystem.isChecked = true
            ThemeMode.LIGHT -> binding.rbThemeLight.isChecked = true
            ThemeMode.DARK -> binding.rbThemeDark.isChecked = true
        }
        binding.rgTheme.setOnCheckedChangeListener { _, checkedId ->
            prefs.themeMode = when (checkedId) {
                binding.rbThemeLight.id -> ThemeMode.LIGHT
                binding.rbThemeDark.id -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }
        }
    }
}
