package com.xiaobenzhang.zhuyin

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice as TtsVoice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.MessageDigest
import java.util.Locale
import kotlin.coroutines.resume

/** 跟 tools/build_content.py 的 key() 相同：tts 文字的 MD5 前 16 碼 */
fun voiceKey(tts: String): String {
    val d = MessageDigest.getInstance("MD5").digest(tts.toByteArray(Charsets.UTF_8))
    return d.joinToString("") { "%02x".format(it) }.take(16)
}

/**
 * 老師的聲音。
 * 1. 如果 assets/voice/<key>.mp3 存在（Azure 預先產生的高品質女聲）就播放音檔
 * 2. 否則用手機內建的台灣中文語音
 */
class Voice(private val ctx: Context) {
    var speaking by mutableStateOf(false)
        private set
    var ready by mutableStateOf(false)
        private set
    var hasTaiwanVoice by mutableStateOf(true)
        private set
    var onSpeakingChanged: ((Boolean) -> Unit)? = null

    private val prefs = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var player: MediaPlayer? = null
    private var counter = 0
    private var currentId: String? = null
    private var pending: (() -> Unit)? = null
    private var queued: Pair<String, String>? = null
    private val assetKeys: Set<String> = runCatching {
        ctx.assets.list("voice")?.filter { it.endsWith(".mp3") }?.map { it.removeSuffix(".mp3") }?.toSet()
    }.getOrNull() ?: emptySet()

    val usingRecordedVoice: Boolean get() = assetKeys.isNotEmpty()

    var rate: Float = prefs.getFloat("rate", 0.85f)
        set(v) {
            field = v
            prefs.edit().putFloat("rate", v).apply()
            tts?.setSpeechRate(v)
        }

    init {
        val google = "com.google.android.tts"
        val hasGoogle = runCatching { ctx.packageManager.getPackageInfo(google, 0); true }.getOrDefault(false)
        val listener = TextToSpeech.OnInitListener { status ->
            main.post { if (status == TextToSpeech.SUCCESS) setup() else ready = false }
        }
        tts = if (hasGoogle) TextToSpeech(ctx, listener, google) else TextToSpeech(ctx, listener)
    }

    private fun setup() {
        val t = tts ?: return
        val r = t.setLanguage(Locale.TAIWAN)
        hasTaiwanVoice = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
        t.setSpeechRate(rate)
        t.setPitch(1.1f)
        val voices = taiwanVoices()
        val saved = prefs.getString("voice", null)
        val chosen = voices.firstOrNull { it.name == saved }
            ?: voices.firstOrNull { it.name.contains("ctc") }          // Google 台灣女聲
            ?: voices.firstOrNull { !it.isNetworkConnectionRequired }
            ?: voices.firstOrNull()
        if (chosen != null) runCatching { t.voice = chosen }
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                main.post { finish(utteranceId) }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                main.post { finish(utteranceId) }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                main.post { finish(utteranceId) }
            }
        })
        ready = true
        queued?.let { (text, id) ->
            queued = null
            if (id == currentId) t.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
        }
    }

    fun taiwanVoices(): List<TtsVoice> = runCatching {
        tts?.voices.orEmpty().filter { v ->
            val l = v.locale
            (l.language == "zh" || l.language == "cmn") && l.country.equals("TW", ignoreCase = true) &&
                !v.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }.sortedBy { it.name }
    }.getOrDefault(emptyList())

    fun currentVoiceName(): String? = runCatching { tts?.voice?.name }.getOrNull()

    fun chooseVoice(name: String) {
        val v = taiwanVoices().firstOrNull { it.name == name } ?: return
        runCatching { tts?.voice = v }
        prefs.edit().putString("voice", name).apply()
    }

    /** 唸一句話，唸完呼叫 onDone；回傳這句話的編號 */
    fun speak(text: String, onDone: (() -> Unit)? = null): String {
        stop()
        val id = "u${++counter}"
        if (text.isBlank()) {
            onDone?.invoke(); return id
        }
        currentId = id
        pending = onDone
        updateSpeaking(true)
        val k = voiceKey(text)
        if (k in assetKeys && playAsset(k, id)) return id
        val t = tts
        if (t == null || !ready) {
            queued = text to id
            // 語音引擎一直沒準備好的話，不要讓畫面卡住
            main.postDelayed({ if (currentId == id && !ready) finish(id) }, 4000)
            return id
        }
        if (t.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) {
            main.post { finish(id) }
        }
        return id
    }

    /** 給 coroutine 用：唸完才繼續 */
    suspend fun say(text: String): Unit = suspendCancellableCoroutine<Unit> { cont ->
        val id = speak(text) { if (cont.isActive) cont.resume(Unit) }
        cont.invokeOnCancellation { main.post { if (currentId == id) stop() } }
    }

    private fun playAsset(k: String, id: String): Boolean = try {
        val afd = ctx.assets.openFd("voice/$k.mp3")
        val mp = MediaPlayer()
        mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
        afd.close()
        mp.setOnCompletionListener { finish(id) }
        mp.setOnErrorListener { _, _, _ -> finish(id); true }
        mp.prepare()
        mp.start()
        player = mp
        true
    } catch (e: Exception) {
        false
    }

    private fun finish(id: String?) {
        if (id == null || id != currentId) return
        currentId = null
        releasePlayer()
        updateSpeaking(false)
        val p = pending
        pending = null
        p?.invoke()
    }

    fun stop() {
        currentId = null
        pending = null
        queued = null
        runCatching { tts?.stop() }
        releasePlayer()
        updateSpeaking(false)
    }

    private fun releasePlayer() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
    }

    private fun updateSpeaking(v: Boolean) {
        if (speaking != v) {
            speaking = v
            onSpeakingChanged?.invoke(v)
        }
    }

    fun release() {
        stop()
        tts?.shutdown()
        tts = null
    }
}

/** 聽小朋友唸（Android 內建語音辨識，台灣中文） */
class Ear(private val ctx: Context) {
    var listening by mutableStateOf(false)
        private set
    var level by mutableFloatStateOf(0f)
        private set
    private var sr: SpeechRecognizer? = null
    private var callback: ((List<String>) -> Unit)? = null

    fun available(): Boolean = runCatching { SpeechRecognizer.isRecognitionAvailable(ctx) }.getOrDefault(false)

    fun listen(onResult: (List<String>) -> Unit) {
        cancel()
        val r = runCatching { SpeechRecognizer.createSpeechRecognizer(ctx) }.getOrNull()
        if (r == null) {
            onResult(emptyList()); return
        }
        sr = r
        callback = onResult
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) = deliver(emptyList())
            override fun onResults(results: Bundle?) =
                deliver(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty())
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-TW")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "zh-TW")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
        }
        listening = true
        runCatching { r.startListening(intent) }.onFailure { deliver(emptyList()) }
    }

    private fun deliver(results: List<String>) {
        val cb = callback
        callback = null
        teardown()
        cb?.invoke(results)
    }

    private fun teardown() {
        listening = false
        level = 0f
        val r = sr
        sr = null
        r?.let { runCatching { it.cancel() }; runCatching { it.destroy() } }
    }

    fun cancel() {
        callback = null
        teardown()
    }

    companion object {
        /** 小朋友唸的內容裡，有任何一個可接受的同音字就算對 */
        fun matches(results: List<String>, accept: String, lenient: Boolean): Boolean {
            val heard = results.map { it.trim() }.filter { it.isNotEmpty() }
            if (heard.isEmpty()) return false
            if (lenient) return true
            val ok = accept.toSet()
            return heard.any { r -> r.take(4).any { it in ok } }
        }
    }
}

/** 背景音樂 + 答對答錯音效 */
class Sound(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        ).build()
    private val okId = pool.load(ctx, R.raw.sfx_correct, 1)
    private val badId = pool.load(ctx, R.raw.sfx_wrong, 1)
    private fun song(ctx: Context, id: Int) = runCatching { MediaPlayer.create(ctx, id) }.getOrNull()?.apply { isLooping = true }
    private val mainSong = song(ctx, R.raw.bgm_main)
    private val lessonSong = song(ctx, R.raw.bgm_lesson)
    private var bgm: MediaPlayer? = mainSong
    private var ducked = false
    private var active = false

    var musicOn by mutableStateOf(prefs.getBoolean("music", true))
        private set

    init {
        applyVolume()
    }

    fun correct() {
        pool.play(okId, 0.7f, 0.7f, 1, 0, 1f)
    }

    fun wrong() {
        pool.play(badId, 0.6f, 0.6f, 1, 0, 1f)
    }

    fun resume() {
        active = true
        if (musicOn) runCatching { bgm?.start() }
    }

    fun pause() {
        active = false
        runCatching { if (bgm?.isPlaying == true) bgm?.pause() }
    }

    /** 關卡裡換成比較安靜的那一首 */
    fun lesson(on: Boolean) {
        val to = if (on) lessonSong else mainSong
        if (to === bgm) return
        runCatching { if (bgm?.isPlaying == true) bgm?.pause() }
        bgm = to
        applyVolume()
        if (musicOn && active) runCatching { bgm?.start() }
    }

    /** 老師說話、小朋友唸的時候把音樂調小 */
    fun duck(on: Boolean) {
        ducked = on
        applyVolume()
    }

    private fun applyVolume() {
        val v = if (ducked) 0.05f else 0.2f
        runCatching { bgm?.setVolume(v, v) }
    }

    fun toggleMusic() {
        musicOn = !musicOn
        prefs.edit().putBoolean("music", musicOn).apply()
        if (musicOn && active) runCatching { bgm?.start() } else runCatching { if (bgm?.isPlaying == true) bgm?.pause() }
    }

    fun release() {
        runCatching { mainSong?.release() }
        runCatching { lessonSong?.release() }
        pool.release()
    }
}

/** 整個 APP 共用的東西 */
class AppState(private val app: Context) {
    private val ctx get() = app
    init {
        ZyFix.load(ctx)
    }

    val content = ContentRepo.get(ctx)
    val progress = Progress(ctx)
    val voice = Voice(ctx)
    val ear = Ear(ctx)
    val sound = Sound(ctx)
    val shop = Shop(ctx)

    init {
        // 先把每個動作的第一格讀好，換動作時才不會閃一下
        MainScope().launch { Stills.preload(ctx.resources) }
    }

    private val prefs = ctx.getSharedPreferences("ui", Context.MODE_PRIVATE)
    private var picked by mutableIntStateOf(prefs.getInt("grade", 1))

    /** 現在玩幾年級（沒有 PRO 就是一年級） */
    val grade: Int get() = if (canPlay(picked)) picked else 1

    fun canPlay(g: Int) = g == 1 || shop.pro

    fun chooseGrade(g: Int) {
        picked = g
        prefs.edit().putInt("grade", g).apply()
    }

    /** 每個年級一張 3D 地圖 */
    private var worldNow: World3D? = null
    val world: World3D
        get() = worldNow?.takeIf { it.grade == grade } ?: World3D(app, content, progress, grade).also { worldNow = it }

    /** 國字旁邊要不要標注音 */
    var zhuyinOn by mutableStateOf(prefs.getBoolean("zhuyin", true))
        private set

    fun toggleZhuyin() {
        zhuyinOn = !zhuyinOn
        prefs.edit().putBoolean("zhuyin", zhuyinOn).apply()
    }

    init {
        voice.onSpeakingChanged = { sound.duck(it || ear.listening) }
    }

    fun release() {
        ear.cancel()
        voice.release()
        sound.release()
    }
}
