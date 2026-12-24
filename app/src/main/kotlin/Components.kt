package com.jerry.zhuyinquest

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Pal {
    val Ink = C.Ink
    val Soft = C.Brown
    val Cream = C.Cream
    val Card = C.Card
    val Pink = C.Red
    val Purple = C.Board
    val Yellow = C.Sun
    val Green = C.Green
    val Red = C.Red
    val Blue = C.Blue
    val Locked = Color(0xFFD8C7A8)
    val Grid = Color(0xFFF2B8B8)
}

/** 平板放大比例 */
val LocalScale = compositionLocalOf { 1f }

@Composable
fun s(v: Int): TextUnit = (v * LocalScale.current).sp

@Composable
fun d(v: Int): Dp = (v * LocalScale.current).dp

private const val BOPO = "ㄅㄆㄇㄈㄉㄊㄋㄌㄍㄎㄏㄐㄑㄒㄓㄔㄕㄖㄗㄘㄙㄧㄨㄩㄚㄛㄜㄝㄞㄟㄠㄡㄢㄣㄤㄥㄦ"
private const val TONES = "ˊˇˋ˙"

fun isZhuyin(t: String) = t.isNotEmpty() && t.all { it in BOPO || it in TONES } && t.any { it in BOPO }
fun isHan(t: String) = t.length == 1 && Character.UnicodeScript.of(t[0].code) == Character.UnicodeScript.HAN

/** 直式注音：符號由上往下，聲調在右邊，輕聲點在上面 */
@Composable
fun ZhuyinVertical(z: String, size: TextUnit, color: Color = Pal.Ink) {
    val light = z.startsWith("˙")
    val tone = z.lastOrNull()?.takeIf { it in "ˊˇˋ" }
    val syms = z.filter { it in BOPO }
    Row(verticalAlignment = Alignment.Bottom) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (light) Text("˙", fontSize = size, lineHeight = size * 0.7f, color = color, style = BaseText)
            syms.forEach {
                Text(it.toString(), fontSize = size, lineHeight = size * 1.08f, color = color, style = BaseText)
            }
        }
        if (tone != null) {
            Text(
                tone.toString(), fontSize = size * 0.9f, color = color, style = BaseText,
                modifier = Modifier.padding(bottom = (size.value * 0.35f).dp),
            )
        }
    }
}

/** 國字 + 右邊直式注音 */
@Composable
fun HanziZhuyin(ch: String, zhuyin: String?, size: TextUnit, color: Color = Pal.Ink) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(ch, fontSize = size, color = color, style = BaseText)
        if (zhuyin != null) ZhuyinVertical(zhuyin, size * 0.26f, color)
    }
}

/** 自動判斷：國字、直式注音或一般文字 */
@Composable
fun Glyph(text: String, size: TextUnit, zhuyin: String? = null, color: Color = Pal.Ink) {
    when {
        isHan(text) -> HanziZhuyin(text, zhuyin, size, color)
        isZhuyin(text) && text.length > 1 -> ZhuyinVertical(text, size * 0.62f, color)
        else -> Text(keepSyllables(text), fontSize = size, color = color, style = BaseText, textAlign = TextAlign.Center)
    }
}

/** 舊名稱：改用新的胖按鈕 */
@Composable
fun BigButton(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fontSize: TextUnit = s(22),
    icon: Int? = null,
    onClick: () -> Unit,
) = BigBtn(text, color, modifier, icon, enabled, fontSize, onClick = onClick)

/** 說話泡泡：白底咖啡色框，右邊有「再聽一次」 */
@Composable
fun SpeechBubble(text: String, modifier: Modifier = Modifier, tailDown: Boolean = false, onReplay: (() -> Unit)? = null) {
    Row(
        modifier.speech(tailDown).padding(horizontal = d(8), vertical = d(4)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ZText(text, Modifier.weight(1f), size = s(22), center = false)
        if (onReplay != null) {
            Box(
                Modifier.size(d(46)).clip(CircleShape).background(C.Tray).clickable(onClick = onReplay),
                contentAlignment = Alignment.Center,
            ) { Icon24(R.drawable.ic_voice, d(26)) }
        }
    }
}

/** 鈴鈴老師（全部用畫的，說話時嘴巴會動） */
@Composable
fun Teacher(size: Dp, talking: Boolean, modifier: Modifier = Modifier) {
    val tr = rememberInfiniteTransition(label = "teacher")
    val mouth by tr.animateFloat(
        0.15f, 1f, infiniteRepeatable(tween(160, easing = LinearEasing), RepeatMode.Reverse), label = "mouth",
    )
    val bob by tr.animateFloat(
        -1f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse), label = "bob",
    )
    val blink by tr.animateFloat(
        0f, 1f, infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart), label = "blink",
    )
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val u = w / 100f
        val dy = bob * 1.2f * u
        val hair = Color(0xFF5B3A29)
        val skin = Color(0xFFFFE0C7)
        // 身體（紫色上衣 + 白領子）
        drawRoundRect(Color(0xFF8E6BD8), Offset(22 * u, 78 * u), Size(56 * u, 30 * u), CornerRadius(22 * u))
        val collar = Path().apply {
            moveTo(40 * u, 78 * u); lineTo(50 * u, 88 * u); lineTo(60 * u, 78 * u); close()
        }
        drawPath(collar, Color.White)
        // 後面的頭髮
        drawCircle(hair, 33 * u, Offset(50 * u, 44 * u + dy))
        drawRoundRect(hair, Offset(17 * u, 44 * u + dy), Size(66 * u, 34 * u), CornerRadius(14 * u))
        // 臉
        drawCircle(skin, 26 * u, Offset(50 * u, 47 * u + dy))
        // 瀏海
        val bangs = Path().apply {
            moveTo(23 * u, 44 * u + dy)
            quadraticTo(26 * u, 16 * u + dy, 52 * u, 18 * u + dy)
            quadraticTo(78 * u, 18 * u + dy, 77 * u, 44 * u + dy)
            quadraticTo(66 * u, 30 * u + dy, 54 * u, 33 * u + dy)
            quadraticTo(44 * u, 26 * u + dy, 34 * u, 36 * u + dy)
            quadraticTo(28 * u, 40 * u + dy, 23 * u, 44 * u + dy)
            close()
        }
        drawPath(bangs, hair)
        // 鈴鐺髮夾
        drawCircle(C.Sun, 6 * u, Offset(72 * u, 24 * u + dy))
        drawCircle(Color(0xFFE0A800), 1.6f * u, Offset(72 * u, 26.5f * u + dy))
        drawLine(Color(0xFFFF6F91), Offset(66 * u, 19 * u + dy), Offset(78 * u, 19 * u + dy), 3 * u, StrokeCap.Round)
        // 眼睛（偶爾眨眼）
        val eyeH = if (blink > 0.96f) 0.6f * u else 4.2f * u
        listOf(40f, 60f).forEach { x ->
            drawOval(Pal.Ink, Offset(x * u - 3 * u, 47 * u + dy - eyeH / 2), Size(6 * u, eyeH))
            if (blink <= 0.96f) drawCircle(Color.White, 1.1f * u, Offset(x * u + 1 * u, 46 * u + dy))
        }
        // 臉頰
        drawCircle(Color(0xFFFF6F91).copy(alpha = 0.35f), 4.5f * u, Offset(34 * u, 56 * u + dy))
        drawCircle(Color(0xFFFF6F91).copy(alpha = 0.35f), 4.5f * u, Offset(66 * u, 56 * u + dy))
        // 嘴巴
        if (talking) {
            val h = (2.5f + 6f * mouth) * u
            drawOval(Color(0xFFC2185B), Offset(45 * u, 58 * u + dy), Size(10 * u, h))
        } else {
            drawArc(
                Color(0xFFC2185B), 20f, 140f, false, Offset(43 * u, 52 * u + dy), Size(14 * u, 10 * u),
                style = Stroke(2.4f * u, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
fun Stars(n: Int, size: TextUnit, max: Int = 3) {
    val dp = with(androidx.compose.ui.platform.LocalDensity.current) { size.toDp() }
    Row(horizontalArrangement = Arrangement.spacedBy(dp * 0.08f)) {
        repeat(max) { i ->
            Icon24(R.drawable.ic_star, dp, Modifier.alpha(if (i < n) 1f else 0.25f))
        }
    }
}

@Composable
fun Dim(visible: Boolean, content: @Composable () -> Unit) {
    Box(Modifier.alpha(if (visible) 1f else 0f)) { content() }
}
