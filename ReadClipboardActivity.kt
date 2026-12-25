package com.example.deshkeyboard

import android.app.Activity
import android.content.ClipboardManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Locale

class ReadClipboardActivity : Activity() {
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val clip = getSystemService(ClipboardManager::class.java)
        val text = clip?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()
        if (text.isNullOrEmpty()) { finish(); return }

        tts = TextToSpeech(this) { status ->
            if (status != TextToSpeech.SUCCESS) { finish(); return@TextToSpeech }
            CoroutineScope(Dispatchers.Main).launch { speak(text) }
        }
    }

    private suspend fun speak(text: String) {
        val bengali = toBengali(text)
        tts?.language = Locale("bn", "IN")
        tts?.setSpeechRate(0.85f)
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { runOnUiThread { finish() } }
            override fun onError(id: String?) { runOnUiThread { finish() } }
        })
        tts?.speak(bengali, TextToSpeech.QUEUE_FLUSH, null, "speak")
    }

    private suspend fun toBengali(text: String): String {
        val identifier = LanguageIdentification.getClient()
        val code = identifier.identifyLanguage(text).await()
        identifier.close()
        if (code == "bn" || code == "und") return text

        val source = TranslateLanguage.fromLanguageTag(code) ?: return text
        val translator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(TranslateLanguage.BENGALI)
                .build()
        )
        return try {
            translator.downloadModelIfNeeded().await()
            translator.translate(text).await()
        } finally {
            translator.close()
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}
