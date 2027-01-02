package com.myperfectoutfit.ui.utils

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

enum class TtsPlaybackState {
    IDLE,
    PLAYING,
    PAUSED
}

class StyleChatTtsHelper(
    private val context: Context
) {
    var playingMessageId by mutableStateOf<String?>(null)
        private set

    var playbackState by mutableStateOf(TtsPlaybackState.IDLE)
        private set

    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    private var currentText: String? = null
    private var cleanText: String? = null
    private var baseOffset: Int = 0
    private var lastSpokenCharIndex: Int = 0
    private var pausedCharIndex: Int = 0

    private val mainHandler = Handler(Looper.getMainLooper())

    init {
        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val locale = Locale.getDefault()
                val result = tts?.setLanguage(locale)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.language = Locale.US
                }
                isTtsReady = true
                setupProgressListener()
            }
        }
    }

    private fun setupProgressListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                mainHandler.post {
                    if (playingMessageId == utteranceId && playbackState != TtsPlaybackState.PAUSED) {
                        playbackState = TtsPlaybackState.PLAYING
                    }
                }
            }

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    if (playingMessageId == utteranceId && playbackState != TtsPlaybackState.PAUSED) {
                        playingMessageId = null
                        playbackState = TtsPlaybackState.IDLE
                        pausedCharIndex = 0
                        baseOffset = 0
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post {
                    if (playingMessageId == utteranceId) {
                        playingMessageId = null
                        playbackState = TtsPlaybackState.IDLE
                        pausedCharIndex = 0
                        baseOffset = 0
                    }
                }
            }

            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                mainHandler.post {
                    if (playingMessageId == utteranceId) {
                        lastSpokenCharIndex = baseOffset + start
                    }
                }
            }
        })
    }

    fun togglePlayPause(messageId: String, text: String) {
        if (playingMessageId == messageId) {
            when (playbackState) {
                TtsPlaybackState.PLAYING -> pause()
                TtsPlaybackState.PAUSED -> resume()
                TtsPlaybackState.IDLE -> play(messageId, text)
            }
        } else {
            play(messageId, text)
        }
    }

    fun play(messageId: String, text: String) {
        stop()
        playingMessageId = messageId
        currentText = text
        val cleaned = stripMarkdown(text)
        cleanText = cleaned
        baseOffset = 0
        lastSpokenCharIndex = 0
        pausedCharIndex = 0

        speakInternal(messageId, cleaned)
    }

    fun pause() {
        if (playbackState == TtsPlaybackState.PLAYING) {
            tts?.stop()
            pausedCharIndex = lastSpokenCharIndex
            playbackState = TtsPlaybackState.PAUSED
        }
    }

    fun resume() {
        val msgId = playingMessageId ?: return
        val rawCleaned = cleanText ?: return

        if (playbackState == TtsPlaybackState.PAUSED) {
            val textToSpeak = if (pausedCharIndex in 1 until rawCleaned.length) {
                rawCleaned.substring(pausedCharIndex)
            } else {
                rawCleaned
            }

            baseOffset = if (pausedCharIndex in 0 until rawCleaned.length) pausedCharIndex else 0
            playbackState = TtsPlaybackState.PLAYING
            speakInternal(msgId, textToSpeak)
        }
    }

    fun stop() {
        tts?.stop()
        playingMessageId = null
        playbackState = TtsPlaybackState.IDLE
        currentText = null
        cleanText = null
        baseOffset = 0
        lastSpokenCharIndex = 0
        pausedCharIndex = 0
    }

    private fun speakInternal(utteranceId: String, text: String) {
        if (!isTtsReady) return
        val params = Bundle()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        playbackState = TtsPlaybackState.PLAYING
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isTtsReady = false
        playbackState = TtsPlaybackState.IDLE
        playingMessageId = null
    }

    private fun stripMarkdown(text: String): String {
        return text
            .replace(Regex("""\*\*|\*|__|#|_|`"""), "")
            .replace(Regex("""^\s*•\s*""", RegexOption.MULTILINE), ". ")
            .trim()
    }
}

@Composable
fun rememberStyleChatTtsHelper(): StyleChatTtsHelper {
    val context = LocalContext.current
    val ttsHelper = remember { StyleChatTtsHelper(context) }

    DisposableEffect(ttsHelper) {
        onDispose {
            ttsHelper.shutdown()
        }
    }

    return ttsHelper
}
