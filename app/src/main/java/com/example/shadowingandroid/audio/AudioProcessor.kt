package com.example.shadowingandroid.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import be.tarsos.dsp.AudioEvent
import be.tarsos.dsp.AudioProcessor as TarsosProcessor
import be.tarsos.dsp.io.TarsosDSPAudioFormat
import be.tarsos.dsp.pitch.PitchDetectionHandler
import be.tarsos.dsp.pitch.PitchProcessor
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

data class ComparisonResult(
    val referencePitch: List<Float>,
    val referenceAmplitude: List<Float>,
    val userPitch: List<Float>,
    val userAmplitude: List<Float>,
    val similarityScore: Float, // 0.0 to 1.0
    val rhythmScore: Float,
    val pitchScore: Float
)

class AudioProcessor(private val context: Context) {

    companion object {
        private const val TAG = "AudioProcessor"
        private const val OVERLAP = 0
        // Target ~40ms windows for 25 FPS visualization/analysis
        private const val TARGET_TIME_STEP = 0.040
    }

    fun process(referenceFile: File, userFile: File): ComparisonResult {
        val (refPitch, refAmp) = extractFeatures(referenceFile)
        val (userPitch, userAmp) = extractFeatures(userFile)

        return compareSignals(refPitch, refAmp, userPitch, userAmp)
    }

    private fun extractFeatures(file: File): Pair<List<Float>, List<Float>> {
        val pitches = mutableListOf<Float>()
        val amplitudes = mutableListOf<Float>()

        // 1. Decode audio file to PCM float array, AND get sample rate
        val (pcmData, sampleRate) = decodeToPcm(file) ?: return Pair(emptyList(), emptyList())

        // 2. Setup Processors
        val bufferSize = (sampleRate * TARGET_TIME_STEP).toInt()
        
        // Pitch Detection (YIN)
        val pitchHandler = PitchDetectionHandler { result, _ ->
            val pitch = result.pitch
            if (pitch != -1f) {
                pitches.add(pitch)
            } else {
                pitches.add(0f) 
            }
        }
        val pitchProcessor = PitchProcessor(PitchProcessor.PitchEstimationAlgorithm.YIN, sampleRate.toFloat(), bufferSize, pitchHandler)

        // Amplitude (RMS)
        val amplitudeProcessor = object : TarsosProcessor {
            override fun process(audioEvent: AudioEvent): Boolean {
                val buffer = audioEvent.floatBuffer
                var sum = 0.0
                for (sample in buffer) {
                    sum += sample * sample
                }
                val rms = sqrt(sum / buffer.size).toFloat()
                amplitudes.add(rms)
                return true
            }

            override fun processingFinished() {}
        }

        // 3. Manual Dispatch Loop (No AudioDispatcher needed since we have floats)
        val format = TarsosDSPAudioFormat(sampleRate.toFloat(), 16, 1, true, false)
        var offset = 0
        // We need strict framing.
        while (offset + bufferSize <= pcmData.size) {
            // Create AudioEvent
            val audioEvent = AudioEvent(format)
            
            // Slice the float array
            val chunk = FloatArray(bufferSize)
            System.arraycopy(pcmData, offset, chunk, 0, bufferSize)
            
            audioEvent.floatBuffer = chunk
            audioEvent.overlap = 0
            
            // Process
            pitchProcessor.process(audioEvent)
            amplitudeProcessor.process(audioEvent)
            
            offset += bufferSize // No overlap
        }
        
        // Handle finished
        pitchProcessor.processingFinished()
        amplitudeProcessor.processingFinished()

        return Pair(pitches, amplitudes)
    }

    private fun compareSignals(
        refPitch: List<Float>,
        refAmp: List<Float>,
        userPitch: List<Float>,
        userAmp: List<Float>
    ): ComparisonResult {
        // Strict frame-by-frame comparison
        val maxLength = kotlin.math.max(refPitch.size, userPitch.size)
        
        if (maxLength == 0) return ComparisonResult(emptyList(), emptyList(), emptyList(), emptyList(), 0f, 0f, 0f)

        var pitchErrorSum = 0f
        var rhythmErrorSum = 0f
        
        for (i in 0 until maxLength) {
            val rP = if (i < refPitch.size) refPitch[i] else 0f
            val uP = if (i < userPitch.size) userPitch[i] else 0f
            
            val rA = if (i < refAmp.size) refAmp[i] else 0f
            val uA = if (i < userAmp.size) userAmp[i] else 0f

            // Pitch Error
            // Only compare if reference has pitch
            if (rP > 0) {
                if (uP > 0) {
                    pitchErrorSum += abs(rP - uP)
                } else {
                    // Penalty for missing pitch where there should be one
                    pitchErrorSum += 150f 
                }
            } else {
                 // Reference is silent. If user sings, it's a timing error, but maybe less severe for pitch score?
                 if (uP > 0) {
                     pitchErrorSum += 50f
                 }
            }

            // Rhythm/Amplitude Error
            rhythmErrorSum += abs(rA - uA)
        }

        val avgPitchError = pitchErrorSum / maxLength
        val avgRhythmError = rhythmErrorSum / maxLength

        // Heuristic Scoring
        // Assuming typical pitch error of 50Hz is "okay" -> score 0.9?
        // 150Hz error -> score 0.
        val pitchScore = (1.0f - (avgPitchError / 200f)).coerceIn(0f, 1f)
        
        // Amplitude is 0.0-1.0 (usually small RMS). 
        // Error of 0.1 is significant.
        val rhythmScore = (1.0f - (avgRhythmError * 5)).coerceIn(0f, 1f)

        val totalScore = (pitchScore * 0.6f + rhythmScore * 0.4f) // Weight pitch slightly higher?

        return ComparisonResult(
            refPitch, refAmp,
            userPitch, userAmp,
            totalScore,
            rhythmScore,
            pitchScore
        )
    }

    private fun decodeToPcm(file: File): Pair<FloatArray, Int>? {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
        } catch (e: IOException) {
            Log.e(TAG, "Failed to set data source", e)
            return null
        }

        var format: MediaFormat? = null
        var selectedTrack = -1

        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME)
            if (mime?.startsWith("audio/") == true) {
                extractor.selectTrack(i)
                selectedTrack = i
                format = f
                break
            }
        }

        if (selectedTrack == -1 || format == null) {
            Log.e(TAG, "No audio track found")
            return null
        }

        // Verify Channel Count
        val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 1
        val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100

        val decoder = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        decoder.configure(format, null, null, 0)
        decoder.start()

        val info = MediaCodec.BufferInfo()
        val outputBuffers = mutableListOf<Float>()
        var isEOS = false
        
        while (!isEOS) {
            val inputIndex = decoder.dequeueInputBuffer(10000)
            if (inputIndex >= 0) {
                val buffer = decoder.getInputBuffer(inputIndex)
                val sampleSize = extractor.readSampleData(buffer!!, 0)
                if (sampleSize < 0) {
                    decoder.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    isEOS = true
                } else {
                    decoder.queueInputBuffer(inputIndex, 0, sampleSize, extractor.sampleTime, 0)
                    extractor.advance()
                }
            }

            val outputIndex = decoder.dequeueOutputBuffer(info, 10000)
            if (outputIndex >= 0) {
                val buffer = decoder.getOutputBuffer(outputIndex)
                if (buffer != null && info.size > 0) {
                    buffer.position(info.offset)
                    buffer.limit(info.offset + info.size)
                    buffer.order(ByteOrder.LITTLE_ENDIAN)
                    
                    val shortBuffer = buffer.asShortBuffer()
                    
                    // Process samples
                    while (shortBuffer.hasRemaining()) {
                        // If Stereo, average to Mono. If Mono, just take it.
                        // We read 'channels' samples to get one frame
                        var sum = 0f
                        for (c in 0 until channels) {
                            if (shortBuffer.hasRemaining()) {
                                sum += shortBuffer.get()
                            }
                        }
                        val avg = sum / channels
                        // Convert to float -1.0 to 1.0
                        outputBuffers.add(avg / 32768.0f)
                    }
                }
                decoder.releaseOutputBuffer(outputIndex, false)
            } else if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                 // Handle format change if necessary (e.g. sample rate change)
            }
        }
        
        decoder.stop()
        decoder.release()
        extractor.release()

        return Pair(outputBuffers.toFloatArray(), sampleRate)
    }
}


