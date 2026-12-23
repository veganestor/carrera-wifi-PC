package com.example.audio

import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Platform abstraction replacing Android's TextToSpeech for desktop voices.
 * When native desktop TTS is unavailable (e.g., Linux headless or Spanish pack absent),
 * FamilyVoiceEngine seamlessly uses GameAudioEngine's real-time formant voice synthesizer.
 */
interface DesktopSpeechAdapter {
    val isAvailable: Boolean
    fun speak(text: String, pitch: Float, rate: Float): Boolean
    fun stop()
    fun release()
}

/**
 * Offline Windows SAPI speech adapter via PowerShell System.Speech (only activates on Windows OS).
 * Zero external dependencies and 100% offline. Automatically reports isAvailable = false on
 * non-Windows systems so FamilyVoiceEngine falls back cleanly to PCM formant voices.
 */
class WindowsSapiSpeechAdapter : DesktopSpeechAdapter {
    private val isWindows: Boolean =
        System.getProperty("os.name", "").lowercase().contains("win")

    private val released = AtomicBoolean(false)
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "CarreraWiFi-WindowsSpeech").apply { isDaemon = true }
    }

    @Volatile
    private var activeProcess: Process? = null

    override val isAvailable: Boolean
        get() = isWindows && !released.get()

    override fun speak(text: String, pitch: Float, rate: Float): Boolean {
        if (!isAvailable) return false
        val cleanText = text
            .replace("\"", " ")
            .replace("'", " ")
            .replace("`", " ")
            .replace("$", " ")
            .trim()
        if (cleanText.isEmpty()) return false

        // Map Android TTS rate (0.7..1.5) to Windows SAPI rate (-10..10)
        val sapiRate = ((rate - 1.0f) * 8f).toInt().coerceIn(-4, 6)
        stop()
        return try {
            executor.execute {
                if (released.get()) return@execute
                runCatching {
                    val script =
                        "Add-Type -AssemblyName System.Speech; " +
                            "\$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
                            "\$v = \$s.GetInstalledVoices() | Where-Object { \$_.VoiceInfo.Culture.TwoLetterISOLanguageName -eq 'es' } | Select-Object -First 1; " +
                            "if (\$v) { \$s.SelectVoice(\$v.VoiceInfo.Name) }; " +
                            "\$s.Rate = $sapiRate; " +
                            "\$s.Speak('$cleanText'); " +
                            "\$s.Dispose()"
                    val proc = ProcessBuilder(
                        "powershell.exe",
                        "-NoProfile",
                        "-NonInteractive",
                        "-WindowStyle",
                        "Hidden",
                        "-Command",
                        script
                    ).start()
                    activeProcess = proc
                    proc.waitFor()
                }
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    override fun stop() {
        runCatching { activeProcess?.destroyForcibly() }
        activeProcess = null
    }

    override fun release() {
        if (!released.compareAndSet(false, true)) return
        stop()
        runCatching { executor.shutdownNow() }
    }
}

/**
 * Deterministic no-op speech adapter for tests and non-Windows/offline synthetic-only voice mode.
 */
class SyntheticOnlySpeechAdapter : DesktopSpeechAdapter {
    override val isAvailable: Boolean = false
    override fun speak(text: String, pitch: Float, rate: Float): Boolean = false
    override fun stop() = Unit
    override fun release() = Unit
}
