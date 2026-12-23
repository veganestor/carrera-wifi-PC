package com.example.audio

import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine

/**
 * Platform abstraction replacing Android's AudioTrack for desktop PCM stereo streaming.
 */
interface DesktopAudioSink {
    fun open(sampleRate: Int, channels: Int, bufferBytes: Int): Boolean
    fun write(pcmInterleaved: ShortArray, length: Int): Int
    fun close()
}

/**
 * Real-time JDK AudioSystem SourceDataLine sink (22050 Hz, 16-bit signed stereo PCM, little-endian).
 * Works natively on Windows, Linux, and macOS with zero external native libraries.
 */
class JavaSoundAudioSink : DesktopAudioSink {
    private var line: SourceDataLine? = null
    private var byteBuffer = ByteArray(0)

    override fun open(sampleRate: Int, channels: Int, bufferBytes: Int): Boolean {
        return try {
            val format = AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED,
                sampleRate.toFloat(),
                16,
                channels,
                channels * 2,
                sampleRate.toFloat(),
                false // little-endian
            )
            val info = DataLine.Info(SourceDataLine::class.java, format)
            if (!AudioSystem.isLineSupported(info)) return false
            val opened = AudioSystem.getLine(info) as SourceDataLine
            opened.open(format, bufferBytes.coerceAtLeast(4096))
            opened.start()
            line = opened
            true
        } catch (_: Throwable) {
            close()
            false
        }
    }

    override fun write(pcmInterleaved: ShortArray, length: Int): Int {
        val activeLine = line ?: return -1
        val neededBytes = length * 2
        if (byteBuffer.size < neededBytes) {
            byteBuffer = ByteArray(neededBytes)
        }
        var bIdx = 0
        for (i in 0 until length) {
            val s = pcmInterleaved[i].toInt()
            byteBuffer[bIdx++] = (s and 0xFF).toByte()
            byteBuffer[bIdx++] = ((s ushr 8) and 0xFF).toByte()
        }
        return activeLine.write(byteBuffer, 0, neededBytes) / 2
    }

    override fun close() {
        val active = line
        line = null
        if (active != null) {
            runCatching {
                active.stop()
                active.flush()
                active.close()
            }
        }
    }
}

/**
 * Fallback no-op paced sink for headless environments (e.g., CI servers without sound hardware)
 * so the real-time PCM synthesis pipeline executes safely without throwing or busy-spinning.
 */
class HeadlessAudioSink(
    private val sampleRateFallback: Int = 22050
) : DesktopAudioSink {
    @Volatile
    var totalSamplesRendered: Long = 0L
        private set

    @Volatile
    var peakAbsAmplitude: Int = 0
        private set

    private var sampleRate: Int = sampleRateFallback
    private var channels: Int = 2
    private var openFlag: Boolean = false

    override fun open(sampleRate: Int, channels: Int, bufferBytes: Int): Boolean {
        this.sampleRate = sampleRate.coerceAtLeast(8000)
        this.channels = channels.coerceAtLeast(1)
        this.openFlag = true
        return true
    }

    override fun write(pcmInterleaved: ShortArray, length: Int): Int {
        if (!openFlag) return -1
        var localPeak = peakAbsAmplitude
        for (i in 0 until length) {
            val v = kotlin.math.abs(pcmInterleaved[i].toInt())
            if (v > localPeak) localPeak = v
        }
        peakAbsAmplitude = localPeak
        totalSamplesRendered += length.toLong()
        val chunkMs = ((length / channels) * 1000L / sampleRate).coerceIn(5L, 40L)
        try {
            Thread.sleep(chunkMs)
        } catch (_: InterruptedException) {
            return -1
        }
        return length
    }

    override fun close() {
        openFlag = false
    }
}
