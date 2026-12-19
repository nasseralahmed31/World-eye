package com.eyeoftheworld.app.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class SmartVoiceAnnouncer(context: Context) {

    private var tts: TextToSpeech? = null
    private var ready = false
    private var lastSpokenText = ""
    private var lastSpokenAt = 0L

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val arabicLocale = Locale.forLanguageTag("ar")
                val res = tts?.setLanguage(arabicLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.US)
                }
                tts?.setSpeechRate(1.05f)
                ready = true
            }
        }
    }

    fun announceIfNew(text: String, minCooldownMs: Long = 4500L) {
        if (!ready || text.isBlank()) return
        val now = System.currentTimeMillis()
        if (text == lastSpokenText && now - lastSpokenAt < minCooldownMs * 2) return
        if (now - lastSpokenAt < minCooldownMs) return

        lastSpokenText = text
        lastSpokenAt = now
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "eye_world_announce")
    }

    fun speakImmediate(text: String) {
        if (!ready || text.isBlank()) return
        lastSpokenText = text
        lastSpokenAt = System.currentTimeMillis()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "eye_world_read")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}
