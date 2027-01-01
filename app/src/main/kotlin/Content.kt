package com.xiaobenzhang.zhuyin

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

/** 一句話：text 顯示在對話框，tts 是實際唸出來的句子 */
data class Line(val text: String, val tts: String)

sealed class Step {
    abstract val line: Line
}

data class SayStep(override val line: Line) : Step()

data class CardStep(
    override val line: Line,
    val main: String,
    val word: String?,
    val emoji: String?,
    val zhuyin: String?,
    val sub: String?,
) : Step()

data class SpeakStep(
    override val line: Line,
    val show: String,
    val accept: String,
    val model: String,
    val lenient: Boolean,
    val zhuyin: String?,
) : Step()

data class PickStep(
    override val line: Line,
    val answer: String,
    val options: List<String>,
    val sound: String?,
    val show: String?,
    val emoji: String?,
    val hint: String? = null,
    /** 閱讀題：可以回頭看文章 */
    val ref: Boolean = false,
) : Step()

/** 閱讀測驗：先讀一篇注音短文 */
data class ReadStep(
    override val line: Line,
    val title: String,
    val lines: List<String>,
    val passage: String,
) : Step()

/** strokes 的座標是 0~100 的方格 */
data class TraceStep(
    override val line: Line,
    val char: String,
    val strokes: List<List<Offset>>,
) : Step()

class Level(val id: String, val title: String, load: () -> List<Step>) {
    /** 300 關一次全部解析太慢，玩到才讀 */
    val steps: List<Step> by lazy(load)
}

data class Chapter(
    val id: String,
    /** 幾年級（一年級免費，二年級以上是 PRO） */
    val grade: Int,
    val title: String,
    val emoji: String,
    val subtitle: String,
    val color: Color,
    val levels: List<Level>,
    /** 測驗題庫：每一關都直接開放 */
    val open: Boolean = false,
    /** 短名稱（首頁章節列用） */
    val short: String = title.takeLast(2),
)

data class Content(
    val teacher: String,
    val common: Map<String, List<Line>>,
    val chapters: List<Chapter>,
) {
    fun ofGrade(g: Int): List<IndexedValue<Chapter>> = chapters.withIndex().filter { it.value.grade == g }
    fun lines(key: String): List<Line> = common[key].orEmpty()
    fun random(key: String): Line = lines(key).randomOrNull() ?: Line("", "")
}

object ContentRepo {
    @Volatile
    private var cached: Content? = null

    fun get(ctx: Context): Content = cached ?: synchronized(this) {
        cached ?: load(ctx).also { cached = it }
    }

    private fun load(ctx: Context): Content {
        val json = ctx.assets.open("content.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(json)
        val common = mutableMapOf<String, List<Line>>()
        val c = root.getJSONObject("common")
        c.keys().forEach { k -> common[k] = c.getJSONArray(k).objects().map { it.line() } }
        val chapters = root.getJSONArray("chapters").objects().map { ch ->
            Chapter(
                id = ch.getString("id"),
                grade = ch.optInt("grade", 1),
                title = ch.getString("title"),
                emoji = ch.getString("emoji"),
                subtitle = ch.getString("subtitle"),
                color = Color(android.graphics.Color.parseColor(ch.getString("color"))),
                levels = ch.getJSONArray("levels").objects().map { lv ->
                    Level(lv.getString("id"), lv.getString("title")) { lv.getJSONArray("steps").objects().map { parseStep(it) } }
                },
                open = ch.optBoolean("open", false),
                short = ch.optString("short", ch.getString("title").takeLast(2)),
            )
        }
        return Content(root.getString("teacher"), common, chapters)
    }

    private fun parseStep(o: JSONObject): Step {
        val line = o.line()
        return when (o.getString("t")) {
            "card" -> CardStep(line, o.getString("main"), o.opt2("word"), o.opt2("emoji"), o.opt2("zhuyin"), o.opt2("sub"))
            "speak" -> SpeakStep(
                line, o.getString("show"), o.getString("accept"), o.getString("model"),
                o.optBoolean("lenient", false), o.opt2("zhuyin"),
            )
            "pick" -> PickStep(
                line, o.getString("answer"), o.getJSONArray("options").strings(),
                o.opt2("sound"), o.opt2("show"), o.opt2("emoji"), o.opt2("hint"), o.optBoolean("ref", false),
            )
            "read" -> ReadStep(line, o.getString("title"), o.getJSONArray("lines").strings(), o.getString("passage"))
            "trace" -> TraceStep(
                line, o.getString("char"),
                o.getJSONArray("strokes").arrays().map { s ->
                    s.arrays().map { p -> Offset(p.getDouble(0).toFloat(), p.getDouble(1).toFloat()) }
                },
            )
            else -> SayStep(line)
        }
    }

    private fun JSONObject.line() = Line(getString("text"), getString("tts"))
    private fun JSONObject.opt2(k: String): String? = if (has(k) && !isNull(k)) getString(k) else null
    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
    private fun JSONArray.arrays(): List<JSONArray> = (0 until length()).map { getJSONArray(it) }
    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
}

/** 學習進度：每關的星星數（0 = 還沒過關） */
class Progress(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("progress", Context.MODE_PRIVATE)

    fun stars(levelId: String): Int = prefs.getInt("stars_$levelId", 0)

    fun save(levelId: String, stars: Int) {
        if (stars > stars(levelId)) prefs.edit().putInt("stars_$levelId", stars).apply()
    }

    /** 每一章的第一關都開放；章內要依序過關 */
    fun unlocked(chapter: Chapter, index: Int): Boolean =
        chapter.open || index == 0 || stars(chapter.levels[index - 1].id) > 0

    fun total(content: Content): Int = content.chapters.sumOf { ch -> ch.levels.sumOf { stars(it.id) } }

    // ── 今天的小任務、連續天數 ──
    private fun day(offset: Int = 0): String {
        val c = java.util.Calendar.getInstance()
        c.add(java.util.Calendar.DAY_OF_YEAR, offset)
        return java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(c.time)
    }

    fun todayCount(): Int = if (prefs.getString("day", "") == day()) prefs.getInt("dayCount", 0) else 0

    /** 每過一關呼叫一次 */
    fun recordFinish() {
        val today = day()
        val last = prefs.getString("day", "")
        val e = prefs.edit()
        if (last == today) {
            e.putInt("dayCount", prefs.getInt("dayCount", 0) + 1)
        } else {
            e.putString("day", today).putInt("dayCount", 1)
            val streak = if (last == day(-1)) prefs.getInt("streak", 0) + 1 else 1
            e.putInt("streak", streak)
            if (streak > prefs.getInt("bestStreak", 0)) e.putInt("bestStreak", streak)
        }
        e.apply()
    }

    fun bestStreak(): Int = prefs.getInt("bestStreak", 0)

    fun reset() = prefs.edit().clear().apply()
}
