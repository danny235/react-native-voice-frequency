package com.voicefrequency

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.facebook.react.bridge.*
import com.facebook.react.modules.core.DeviceEventManagerModule
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.sqrt

class VoiceFrequencyModule(reactContext: ReactApplicationContext) :
  ReactContextBaseJavaModule(reactContext) {

  private var audioRecord: AudioRecord? = null
  @Volatile private var isListening = false
  private var recordingThread: Thread? = null
  private var startTime: Long = 0

  override fun getName(): String {
    return "VoiceFrequency" 
  }

  @ReactMethod
  fun start(promise: Promise) {
    if (isListening) {
      promise.reject("ALREADY_RECORDING", "Already recording")
      return
    }

    // Check for microphone permission
    if (ContextCompat.checkSelfPermission(
        reactApplicationContext,
        Manifest.permission.RECORD_AUDIO
      ) != PackageManager.PERMISSION_GRANTED
    ) {
      promise.reject("PERMISSION_DENIED", "Microphone permission not granted")
      return
    }

    try {
      val sampleRate = 32000
      val bufferSize = AudioRecord.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT
      )

      if (bufferSize == AudioRecord.ERROR || bufferSize == AudioRecord.ERROR_BAD_VALUE) {
        promise.reject("BUFFER_ERROR", "Failed to get buffer size")
        return
      }

      audioRecord = AudioRecord(
        MediaRecorder.AudioSource.VOICE_RECOGNITION,
        sampleRate,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
        bufferSize
      )

      if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
        promise.reject("INIT_ERROR", "Failed to initialize AudioRecord")
        return
      }

      audioRecord?.startRecording()
      isListening = true
      startTime = System.currentTimeMillis()

      recordingThread = thread {
        val buffer = ShortArray(1024)
        var frameCount = 0
        
        while (isListening) {
          try {
            val read = audioRecord?.read(buffer, 0, buffer.size) ?: 0
            if (read > 0) {
              frameCount++
              
              // Calculate RMS (Root Mean Square) for more accurate level
              var sumSquares = 0.0
              for (i in 0 until read) {
                val normalized = buffer[i] / 32768.0
                sumSquares += normalized * normalized
              }
              val rms = sqrt(sumSquares / read)
              
              // Convert to dB (decibels)
              val db = if (rms > 0) 20 * kotlin.math.log10(rms) else -100.0
              
              // Normalize to 0-1 range
              val normalizedLevel = ((db + 60) / 60).coerceIn(0.0, 1.0)
              
              // Calculate elapsed time
              val elapsedMs = System.currentTimeMillis() - startTime
              
              // Detect voice activity
              val isVoiceDetected = normalizedLevel > 0.1
              
              sendAudioLevelEvent(
                level = normalizedLevel,
                db = db,
                elapsedMs = elapsedMs,
                isVoiceDetected = isVoiceDetected,
                frameCount = frameCount
              )
            }
            
            Thread.sleep(33) // ~30fps
          } catch (e: InterruptedException) {
            break
          } catch (e: Exception) {
            break
          }
        }
      }

      promise.resolve(true)
    } catch (e: Exception) {
      promise.reject("START_ERROR", "Failed to start recording: ${e.message}")
      stopRecording()
    }
  }

  @ReactMethod
  fun stop(promise: Promise) {
    stopRecording()
    promise.resolve(true)
  }

  private fun stopRecording() {
    isListening = false

    try {
      recordingThread?.interrupt()
      recordingThread = null

      audioRecord?.stop()
      audioRecord?.release()
      audioRecord = null

      sendAudioLevelEvent(
        level = 0.0,
        db = -100.0,
        elapsedMs = 0,
        isVoiceDetected = false,
        frameCount = 0
      )
    } catch (e: Exception) {
      // Silently handle cleanup errors
    }
  }

  override fun onCatalystInstanceDestroy() {
    super.onCatalystInstanceDestroy()
    stopRecording()
  }

  private fun sendAudioLevelEvent(
    level: Double,
    db: Double,
    elapsedMs: Long,
    isVoiceDetected: Boolean,
    frameCount: Int
  ) {
    try {
      val params = Arguments.createMap().apply {
        putDouble("level", level)
        putDouble("db", db)
        putDouble("elapsedMs", elapsedMs.toDouble())
        putBoolean("isVoiceDetected", isVoiceDetected)
        putInt("frameCount", frameCount)
        putString("state", if (isListening) "listening" else "idle")
      }

      reactApplicationContext
        .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
        ?.emit("VF_AUDIO_LEVEL", params)
    } catch (e: Exception) {
      // Silently fail if React context is unavailable
    }
  }

  @ReactMethod
  fun multiply(a: Double, b: Double, promise: Promise) {
    promise.resolve(a * b)
  }
}