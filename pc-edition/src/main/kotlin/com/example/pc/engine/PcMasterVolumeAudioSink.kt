package com.example.pc.engine

import com.example.audio.DesktopAudioSink
import kotlin.math.roundToInt

/**
 * Decorator wrapping any DesktopAudioSink (JavaSoundAudioSink or HeadlessAudioSink)
 * to apply the user's real-time Master Volume (0%..100%) without altering Etapa 1's audio engine.
 */
class MasterVolumeAudioSink(
    private val delegate: DesktopAudioSink,
    private val volumeProvider: () -> Float
) : DesktopAudioSink {
    private var scaledBuffer = ShortArray(0)

    override fun open(sampleRate: Int, channels: Int, bufferBytes: Int): Boolean =
        delegate.open(sampleRate, channels, bufferBytes)

    override fun write(pcmInterleaved: ShortArray, length: Int): Int {
        val gain = volumeProvider().coerceIn(0f, 1f)
        if (gain >= 0.995f) {
            return delegate.write(pcmInterleaved, length)
        }
        if (scaledBuffer.size < length) {
            scaledBuffer = ShortArray(length)
        }
        if (gain <= 0.005f) {
            scaledBuffer.fill(0, 0, length)
        } else {
            for (i in 0 until length) {
                val scaled = (pcmInterleaved[i] * gain).roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                scaledBuffer[i] = scaled.toShort()
            }
        }
        return delegate.write(scaledBuffer, length)
    }

    override fun close() = delegate.close()
}
