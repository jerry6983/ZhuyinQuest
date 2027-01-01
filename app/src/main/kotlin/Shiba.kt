package com.xiaobenzhang.zhuyin

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.annotation.RequiresApi
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** 3D 柴柴的動作（Blender 算的圖，和「心算小達人」共用）。still = 第一格，anim = 會動的 WebP */
enum class ShibaMood(@DrawableRes val still: Int, @RawRes val anim: Int) {
    /** 坐著看你，眨眼、搖尾巴 */
    Happy(R.drawable.shiba_happy, R.raw.shiba_happy_anim),
    /** 舉雙手歡呼：答對了 */
    Cheer(R.drawable.shiba_star, R.raw.shiba_star_anim),
    /** 歪頭摸下巴：答錯了，陪小朋友再想一想 */
    Think(R.drawable.shiba_shock, R.raw.shiba_shock_anim),
    /** 戴學士帽拿教鞭 */
    Teach(R.drawable.shiba_teacher, R.raw.shiba_teacher_anim),
    /** 首頁的大柴柴 */
    Boss(R.drawable.shiba_boss, R.raw.shiba_boss_anim),
}

/** 鈴鈴老師的動作（GPT 設計、Blender 建模，原始檔在 tools/chars3d） */
enum class TeacherMood(@DrawableRes val still: Int, @RawRes val anim: Int) {
    Idle(R.drawable.teacher_idle, R.raw.teacher_idle_anim),
    /** 說話：嘴巴會動，手比向題目 */
    Talk(R.drawable.teacher_talk, R.raw.teacher_talk_anim),
    Cheer(R.drawable.teacher_cheer, R.raw.teacher_cheer_anim),
    /** 答錯了，陪小朋友想一想 */
    Think(R.drawable.teacher_think, R.raw.teacher_think_anim),
}

/** 先把每個動作的第一格讀進記憶體，換動作時馬上就有圖 */
object Stills {
    private val cache = ConcurrentHashMap<Int, ImageBitmap>()
    operator fun get(id: Int) = cache[id]
    suspend fun preload(res: Resources) = withContext(Dispatchers.IO) {
        (ShibaMood.entries.map { it.still } + TeacherMood.entries.map { it.still }).forEach { id ->
            if (cache[id] == null) BitmapFactory.decodeResource(res, id)?.let { cache[id] = it.asImageBitmap() }
        }
    }
}

/** 會動的角色。Android 8（沒有動態 WebP）和載入前先顯示第一格 */
@Composable
private fun AnimPic(@DrawableRes still: Int, @RawRes anim: Int, name: String, modifier: Modifier, alignment: Alignment) {
    val res = LocalContext.current.resources
    val loaded by produceState<Drawable?>(null, anim) {
        value = null
        if (Build.VERSION.SDK_INT >= 28) value = withContext(Dispatchers.IO) { loadAnim(res, anim) }
    }
    val d = loaded
    val painter = if (Build.VERSION.SDK_INT >= 28 && d is AnimatedImageDrawable) remember(d) { AnimPainter(d) }
        else Stills[still]?.let { remember(it) { BitmapPainter(it) } } ?: painterResource(still)
    // graphicsLayer：自成一層，換格時不用重畫整個畫面
    Image(painter, name, modifier.graphicsLayer(), alignment = alignment, contentScale = ContentScale.Fit)
}

@Composable
fun ShibaPic(mood: ShibaMood, modifier: Modifier = Modifier, alignment: Alignment = Alignment.Center) =
    AnimPic(mood.still, mood.anim, "柴柴", modifier, alignment)

/** 圖的寬 ÷ 高 */
const val TEACHER_RATIO = 383f / 760f

/** 鈴鈴老師：柴柴歡呼她就歡呼，說話時嘴巴會動 */
@Composable
fun Teacher(shiba: ShibaMood, talking: Boolean, modifier: Modifier = Modifier) {
    val mood = when {
        shiba == ShibaMood.Cheer -> TeacherMood.Cheer
        talking -> TeacherMood.Talk
        shiba == ShibaMood.Think -> TeacherMood.Think
        else -> TeacherMood.Idle
    }
    Crossfade(mood, modifier, tween(120), label = "teacher") { m ->
        AnimPic(m.still, m.anim, "鈴鈴老師", Modifier.fillMaxSize(), Alignment.BottomCenter)
    }
}

@RequiresApi(28)
private fun loadAnim(res: Resources, id: Int): Drawable? =
    runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(res, id)) }.getOrNull()

/** 把 AnimatedImageDrawable 畫進 Compose；離開畫面就停，不耗電 */
@RequiresApi(28)
private class AnimPainter(private val d: AnimatedImageDrawable) : Painter(), RememberObserver {
    private var tick by mutableIntStateOf(0)
    private val main = Handler(Looper.getMainLooper())
    private val callback = object : Drawable.Callback {
        override fun invalidateDrawable(who: Drawable) { tick++ }
        override fun scheduleDrawable(who: Drawable, what: Runnable, time: Long) { main.postDelayed(what, maxOf(0L, time - SystemClock.uptimeMillis())) }
        override fun unscheduleDrawable(who: Drawable, what: Runnable) { main.removeCallbacks(what) }
    }

    override val intrinsicSize = Size(d.intrinsicWidth.toFloat(), d.intrinsicHeight.toFloat())

    override fun DrawScope.onDraw() {
        tick // 讀一次，換格時才會重畫
        drawIntoCanvas {
            d.setBounds(0, 0, size.width.toInt(), size.height.toInt())
            d.draw(it.nativeCanvas)
        }
    }

    override fun onRemembered() { d.callback = callback; d.setVisible(true, true); d.start() }
    override fun onForgotten() { d.stop(); d.setVisible(false, false); d.callback = null }
    override fun onAbandoned() = onForgotten()
}

