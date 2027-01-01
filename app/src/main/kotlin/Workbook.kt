package com.xiaobenzhang.zhuyin

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

// ─────────────── 關卡的樣式「柴柴的國語作業簿」（GPT 設計稿 C） ───────────────

object W {
    val Paper = Color(0xFFFFFEF9)
    val Ink = Color(0xFF263B33)
    val Green = Color(0xFF739879)
    val GreenDark = Color(0xFF446E4B)
    val Line = Color(0xFFA7C5A4)
    val Rule = Color(0xFFE6EEE3)
    val Mint = Color(0xFFF5F9EF)
    val Mint2 = Color(0xFFDCEBD9)
    val Lip = Color(0xFF89A98A)
    val Gold = Color(0xFFE7BD3D)
    val GoldDark = Color(0xFFB68D20)
    val GoldLight = Color(0xFFFFF0B8)
    val Red = Color(0xFFB54F43)
    val Off = Color(0xFFF0F2ED)
    val OffLine = Color(0xFFCCD4CA)
    val OffText = Color(0xFF6F7C73)
}

/** 作業簿的紙：淡淡的橫線和左邊一條直線 */
fun Modifier.paper(): Modifier = background(W.Paper).drawBehind {
    val gap = 40.dp.toPx()
    var y = gap
    while (y < size.height) {
        drawLine(W.Rule.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        y += gap
    }
    drawLine(W.Rule, Offset(gap, 0f), Offset(gap, size.height), 1.dp.toPx())
}

/** 方方的圖示按鈕 */
@Composable
fun SquareBtn(@DrawableRes icon: Int, gold: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(d(15))
    Box(
        Modifier.size(d(50)).clip(shape).background(if (gold) Color(0xFFFFF3C7) else Color(0xFFF6F8F0))
            .border(1.5.dp, if (gold) Color(0xFFD6B64E) else W.Line, shape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon24(icon, d(26)) }
}

/** 進度格：一格一格的小刻度 */
@Composable
fun Ticks(done: Int, total: Int, modifier: Modifier = Modifier) {
    Row(modifier.height(d(14)), horizontalArrangement = Arrangement.spacedBy(d(4))) {
        val n = total.coerceAtMost(24)
        val k = if (total == 0) 0 else (done * n + total - 1) / total
        repeat(n) { i ->
            val shape = RoundedCornerShape(5.dp)
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(shape).background(if (i < k) W.Green else Color(0xFFE2E7DE))
                    .border(1.dp, if (i < k) Color(0xFF62866A) else Color(0xFFCBD5C9), shape),
            )
        }
    }
}

/** 題目紙卡 */
@Composable
fun NoteCard(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(d(12), d(22), d(12), d(12))
    Box(modifier.clip(shape).background(Color(0xFFFFFDF6)).border(1.5.dp, W.Line, shape).padding(d(14)), contentAlignment = Alignment.Center, content = content)
}

private val btnShape @Composable get() = RoundedCornerShape(d(14))

/** 作業簿按鈕：白底綠邊；primary 是鉛筆黃 */
@Composable
fun NoteBtn(
    label: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
    size: TextUnit = s(20),
    onClick: () -> Unit,
) {
    val shape = btnShape
    Row(
        modifier.heightIn(min = d(60)).clip(shape)
            .background(if (!enabled) W.OffLine else if (primary) W.GoldDark else W.Lip).clickable(enabled = enabled, onClick = onClick)
            .padding(bottom = 4.dp).clip(shape).background(if (!enabled) W.Off else if (primary) W.Gold else W.Mint)
            .border(1.5.dp, if (!enabled) W.OffLine else if (primary) W.GoldDark else W.Line, shape)
            .padding(horizontal = d(12), vertical = d(8)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(d(8), Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon24(icon, d(24), Modifier.alpha(if (enabled) 1f else 0.4f))
        FitZText(label, size, Modifier.weight(1f, fill = false), color = if (enabled) W.Ink else W.OffText)
    }
}

enum class Mark { None, Right, Wrong }

/** 答案卡 */
@Composable
fun AnswerCard(mark: Mark, height: Dp, modifier: Modifier, enabled: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(d(11), d(15), d(10), d(15))
    val (bg, line, lip) = when (mark) {
        Mark.Right -> Triple(Color(0xFFD5ECCB), Color(0xFF5B9A5E), Color(0xFF3F7D45))
        Mark.Wrong -> Triple(W.Off, W.OffLine, W.OffLine)
        Mark.None -> Triple(W.Paper, Color(0xFFB6CBB1), W.Lip)
    }
    Box(
        modifier.heightIn(min = height).alpha(if (mark == Mark.Wrong) 0.6f else 1f).clip(shape).background(lip)
            .clickable(enabled = enabled, onClick = onClick).padding(bottom = 4.dp).clip(shape).background(bg).border(1.5.dp, line, shape)
            .padding(horizontal = d(10), vertical = d(6)),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** 說話框：淡綠底，左下角是尖的；旁邊是黃色喇叭 */
@Composable
fun NoteBubble(text: String, modifier: Modifier = Modifier, onReplay: () -> Unit) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(d(8))) {
        val shape = RoundedCornerShape(d(18), d(18), d(18), d(4))
        Box(
            Modifier.weight(1f).heightIn(min = d(64)).clip(shape).background(W.Mint).border(1.5.dp, W.Line, shape).padding(horizontal = d(12), vertical = d(9)),
            contentAlignment = Alignment.CenterStart,
        ) { ZText(text, size = s(19), color = W.Ink, center = false) }
        SquareBtn(R.drawable.ic_voice, gold = true, onClick = onReplay)
    }
}
