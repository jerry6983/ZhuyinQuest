package com.xiaobenzhang.zhuyin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
