package com.example.deshkeyboard

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Locale

class ScreenReaderService : AccessibilityService() {

    private var tts: TextToSpeech? = null
    private var button: Button? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override fun onServiceConnected() {
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("bn", "IN")
                tts?.setSpeechRate(0.85f)
            }
        }
        showButton()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // কিছু করা হবে না, পড়া শুধু বাটন চাপলে হবে
    }

    override fun onInterrupt() {}

    private fun showButton() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val btn = Button(this).apply {
            text = "🔊"
            setOnClickListener { readScreen() }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
        }
        wm.addView(btn, params)
        button = btn
    }

    private fun readScreen() {
        val root = rootInActiveWindow ?: return
        val lines = mutableListOf<String>()
        collectText(root, lines)
        root.recycle()

        val text = lines.joinToString(". ").take(3000)
        if (text.isBlank()) return
        scope.launch { speakInBengali(text) }
    }

    private fun collectText(node: AccessibilityNodeInfo, out: MutableList<String>) {
        node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
        node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { child ->
                collectText(child, out)
                child.recycle()
            }
        }
    }

    private suspend fun speakInBengali(text: String) {
        val bengali = toBengali(text)
        tts?.speak(bengali, TextToSpeech.QUEUE_FLUSH, null, "screen")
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
        button?.let { (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(it) }
        tts?.shutdown()
        scope.cancel()
        super.onDestroy()
    }
}
