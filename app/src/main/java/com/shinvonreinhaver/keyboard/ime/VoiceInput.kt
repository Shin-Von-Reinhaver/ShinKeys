package com.shinvonreinhaver.keyboard.ime

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Pengetikan suara memakai layanan pengenal suara bawaan sistem ([SpeechRecognizer]). Bila perangkat punya
 * model offline, [preferOffline] memintanya; bila tidak, layanan sistem yang menentukan (bisa butuh internet).
 * Tidak ada audio yang disimpan atau dikirim oleh ShinKey sendiri.
 */
class VoiceInput(private val context: Context, private val callbacks: Callbacks) {

    interface Callbacks {
        fun onListening(on: Boolean)
        fun onPartial(text: String)
        fun onFinal(text: String)
        fun onError(message: String)
    }

    private var recognizer: SpeechRecognizer? = null
    var active = false
        private set

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(languageTag: String, preferOffline: Boolean) {
        stop()
        val r = try { SpeechRecognizer.createSpeechRecognizer(context) } catch (e: Exception) {
            callbacks.onError("Pengenal suara tidak tersedia di perangkat ini")
            return
        }
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onError(error: Int) {
                finish()
                callbacks.onError(errorMessage(error))
            }

            override fun onPartialResults(partialResults: Bundle?) {
                first(partialResults)?.let { callbacks.onPartial(it) }
            }

            override fun onResults(results: Bundle?) {
                val text = first(results)
                finish()
                if (!text.isNullOrBlank()) callbacks.onFinal(text) else callbacks.onError("Tidak ada suara terdeteksi")
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        active = true
        callbacks.onListening(true)
        try {
            r.startListening(intent)
        } catch (e: Exception) {
            finish()
            callbacks.onError("Gagal memulai pengenal suara")
        }
    }

    /** Berhenti mendengarkan dan melepas pengenal. */
    fun stop() {
        val r = recognizer ?: return
        try { r.stopListening() } catch (_: Exception) {}
        finish()
    }

    private fun finish() {
        recognizer?.let { try { it.cancel(); it.destroy() } catch (_: Exception) {} }
        recognizer = null
        if (active) {
            active = false
            callbacks.onListening(false)
        }
    }

    private fun first(b: Bundle?): String? =
        b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()

    companion object {
        fun errorMessage(code: Int): String = when (code) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Izin mikrofon dibutuhkan"
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Tidak ada suara terdeteksi"
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Pengenalan suara butuh internet di perangkat ini"
            SpeechRecognizer.ERROR_AUDIO -> "Mikrofon tidak bisa dipakai"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Pengenal suara sedang sibuk"
            else -> "Pengenalan suara gagal (kode $code)"
        }
    }
}
