package com.garickbox.deepapk

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Голос без native-кода (стадия 3, minSdk 26): STT — системный RecognizerIntent
 * (RECORD_AUDIO не нужен, микрофоном владеет системное приложение),
 * TTS — android.speech.tts.TextToSpeech.
 */
internal object VoiceIO {

    fun createSpeechIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Говорите…")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
    }

    fun extractResult(data: Intent?): String? =
        data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()?.trim()?.takeIf { it.isNotBlank() }
}

/** Синтез речи: ленивая инициализация движка, очередь чанков VoicePolicy. */
internal object VoiceSpeaker {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: List<String> = emptyList()

    fun speak(ctx: Context, rawText: String) {
        val chunks = VoicePolicy.speakChunks(rawText)
        if (chunks.isEmpty()) return
        val engine = tts
        if (engine == null || !ready) {
            pending = chunks
            if (engine == null) init(ctx.applicationContext)
            return
        }
        speakChunks(engine, chunks)
    }

    fun stop() {
        tts?.stop()
        pending = emptyList()
    }

    private fun init(appCtx: Context) {
        tts = TextToSpeech(appCtx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts
                if (engine != null) {
                    val locResult = engine.setLanguage(Locale("ru", "RU"))
                    if (locResult == TextToSpeech.LANG_MISSING_DATA || locResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine.language = Locale.getDefault()
                    }
                    ready = true
                    val toSpeak = pending
                    pending = emptyList()
                    if (toSpeak.isNotEmpty()) speakChunks(engine, toSpeak)
                }
            } else {
                pending = emptyList()
            }
        }
    }

    private fun speakChunks(engine: TextToSpeech, chunks: List<String>) {
        chunks.forEachIndexed { idx, chunk ->
            engine.speak(
                chunk,
                if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                null,
                "deepapk-tts-$idx"
            )
        }
    }
}
