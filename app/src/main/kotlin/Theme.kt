package com.xiaobenzhang.zhuyin

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

// ─────────────── 和「心算小達人」同一套的顏色、字型、元件 ───────────────

object C {
    val Red = Color(0xFFD9381E)
    val RedDark = Color(0xFF9A2210)
    val Blue = Color(0xFF2F7FC1)
    val Green = Color(0xFF3F8F3A)
    val Ink = Color(0xFF3E1D0C)
    val Brown = Color(0xFF6B3A1A)
    val Line = Color(0xFF5B2C10)
    val Frame = Color(0xFF8A4B22)
    val Grey = Color(0xFF9C8468)
    val Cream = Color(0xFFFFF3D2)
    val Card = Color(0xFFFFFBF0)
    val Tray = Color(0xFFF3D7A4)
    val Counter = Color(0xFFC98545)
    val Lip = Color(0xFFE0A35E)
    val Sun = Color(0xFFFFC93C)
    val SunLight = Color(0xFFFFDB75)
    val Board = Color(0xFF2E5E4E)
    val BoardDark = Color(0xFF1D3F33)
    val Chalk = Color(0xFFFFF59D)
    val TagShadow = Color(0xFF7A481A)
    val Tags = listOf(Color(0xFFFFE08A), Color(0xFFBDE6A4), Color(0xFFFFC1B5), Color(0xFFB9E1F7))
}

/** 注音開關（設定裡可以關） */
val LocalZhuyin = compositionLocalOf { true }

/** 粉圓體（justfont Open 粉圓，SIL OFL 授權），只留 App 用到的字；新增文字後執行 tools/make_font.py */
val Huninn = FontFamily(Font(R.font.huninn))
val BaseText = TextStyle(fontFamily = Huninn, fontSynthesis = FontSynthesis.None)
private val tight = BaseText.copy(platformStyle = PlatformTextStyle(includeFontPadding = false))
private val zyStyle = tight.copy(fontSynthesis = FontSynthesis.Weight, fontWeight = FontWeight.Bold)

// ─────────────── 國字旁邊的注音 ───────────────

private data class Token(val text: String, val zy: String?, val tail: String = "", val blank: Boolean = false)

private const val PUNCT = "，：。？！、；」』）"

/** 題目裡的多音字：哪一句的第幾個字要讀什麼（assets/zy.json，由 tools/make_zhuyin.py 產生） */
object ZyFix {
    @Volatile
    private var map: Map<String, Map<Int, String>> = emptyMap()

    fun load(ctx: android.content.Context) {
        val o = org.json.JSONObject(ctx.assets.open("zy.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        val out = HashMap<String, Map<Int, String>>()
        o.keys().forEach { k ->
            out[k] = o.getString(k).split(' ').associate { t -> val n = t.takeWhile { it.isDigit() }; n.toInt() to t.substring(n.length) }
        }
        map = out
    }

    fun of(text: String): Map<Int, String>? = map[text]
}

/** quoted：「」裡面也標注音（讀文章用）；題目裡的「」是要考的字，不標 */
private fun tokenize(text: String, zhuyin: Boolean, quoted: Boolean): List<Token> {
    val out = mutableListOf<Token>()
    val buf = StringBuilder()
    val fix = ZyFix.of(text)
    fun flush() {
        if (buf.isEmpty()) return
        var s = buf.toString()
        buf.clear()
        val lead = s.takeWhile { it in PUNCT }
        if (lead.isNotEmpty() && out.isNotEmpty()) {
            out[out.lastIndex] = out.last().copy(tail = out.last().tail + lead)
            s = s.drop(lead.length)
        }
        // 標點後面可以換行
        val part = StringBuilder()
        s.forEachIndexed { i, c ->
            part.append(c)
            if ((c in PUNCT || c == ' ') && i < s.length - 1) { out += Token(part.toString(), null); part.clear() }
        }
        if (part.isNotEmpty()) out += Token(part.toString(), null)
    }
    var quote = 0
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (c == '「') quote++
        if (c == '」') quote = maxOf(0, quote - 1)
        val on = zhuyin && (quoted || quote == 0)
        if (c == '＿') { flush(); out += Token("", null, blank = true); i++; continue }
        if (on && fix == null && i + 1 < text.length) {
            val p = ZyData.phrases[text.substring(i, i + 2)]
            if (p != null) {
                flush()
                repeat(2) { k -> out += Token(text[i + k].toString(), p[k]) }
                i += 2
                continue
            }
        }
        val zy = if (on) fix?.get(i) ?: ZyData.map[c] else null
        when {
            zy != null -> { flush(); out += Token(c.toString(), zy) }
            c in '\u4e00'..'\u9fff' && text.contains('＿') -> { flush(); out += Token(c.toString(), null) }
            else -> buf.append(c)
        }
        i++
    }
    flush()
    return out
}

/** 窄螢幕（直拿手機）：上方的小牌子只留圖示 */
@Composable
fun isNarrow(): Boolean = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 520

/** 注音句子換行時，不要把同一個字的注音拆開 */
fun keepSyllables(t: String): String = t.replace(Regex("(?<=[ㄅ-ㄩˊˇˋ˙])(?=[ㄅ-ㄩˊˇˋ˙])"), "\u2060")

/** 估計一段文字有幾個字寬，用來自動縮小字級 */
fun textUnits(s: String, zhuyin: Boolean): Float = s.fold(0f) { w, c ->
    w + when {
        c in '\u4e00'..'\u9fff' -> if (zhuyin && ZyData.map.containsKey(c)) 1.54f else 1.04f
        c == ' ' -> 0.3f
        c in "0123456789/+-" -> 0.62f
        else -> 1.02f
    }
}

/** 國字右邊附直排注音的文字，會自動換行；＿ 會畫成黃色空格 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZText(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = s(20),
    color: Color = C.Ink,
    center: Boolean = true,
    quoted: Boolean = false,
) {
    val zhuyin = LocalZhuyin.current
    if (!zhuyin && !text.contains('＿')) {
        Text(text, modifier, fontSize = size, color = color, style = BaseText, lineHeight = size * 1.4f, textAlign = if (center) TextAlign.Center else TextAlign.Start)
        return
    }
    val em = with(LocalDensity.current) { size.toDp() }
    val tokens = remember(text, zhuyin, quoted) { tokenize(text, zhuyin, quoted) }
    FlowRow(modifier, horizontalArrangement = if (center) Arrangement.Center else Arrangement.Start, verticalArrangement = Arrangement.spacedBy(em * 0.12f)) {
        tokens.forEach { t ->
            Row(Modifier.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically) {
                when {
                    t.blank -> Box(
                        Modifier.padding(horizontal = em * 0.1f).size(em * 1.35f, em * 1.4f)
                            .background(W.GoldLight, RoundedCornerShape(em * 0.22f)).border(2.dp, W.GoldDark, RoundedCornerShape(em * 0.22f)),
                    )
                    t.zy == null -> Text(t.text, fontSize = size, color = color, style = BaseText)
                    else -> CharZy(t.text[0], t.zy, size, color)
                }
                if (t.tail.isNotEmpty()) Text(t.tail, fontSize = size, color = color, style = BaseText)
            }
        }
    }
}

/** 一行放不下時會縮小的注音文字 */
@Composable
fun FitZText(text: String, size: TextUnit, modifier: Modifier = Modifier, color: Color = C.Ink, center: Boolean = true) {
    val units = textUnits(text, LocalZhuyin.current)
    BoxWithConstraints(modifier, contentAlignment = if (center) Alignment.Center else Alignment.CenterStart) {
        val fit = with(LocalDensity.current) { (maxWidth / units).toSp() }
        ZText(text, size = if (fit < size) fit else size, color = color, center = center)
    }
}

/** 一個國字 + 右側直排注音，注音欄和國字字面上下切齊 */
@Composable
private fun CharZy(ch: Char, zy: String, size: TextUnit, color: Color) {
    val tone = zy.lastOrNull()?.takeIf { it in "ˊˇˋ" }
    val light = zy.startsWith("˙")
    val symbols = (if (light) "˙" else "") + zy.filter { it !in "ˊˇˋ˙" }
    val em = with(LocalDensity.current) { size.toDp() }
    val face = em * 0.9f
    val slot = face / 3
    val zyFont = size * 0.262f
    val letterW = em * 0.3f
    val toneW = em * 0.14f
    val top = (face - slot * symbols.length) / 2
    Row(Modifier.padding(end = em * 0.06f), verticalAlignment = Alignment.CenterVertically) {
        Text(ch.toString(), fontSize = size, color = color, style = tight)
        Box(Modifier.width(letterW + toneW).height(face)) {
            symbols.forEachIndexed { i, c ->
                Box(Modifier.offset(y = top + slot * i).size(letterW, slot), contentAlignment = Alignment.Center) {
                    Text(c.toString(), fontSize = zyFont, color = color, style = zyStyle, modifier = Modifier.wrapContentSize(unbounded = true))
                }
            }
            if (tone != null) {
                Box(Modifier.offset(x = letterW, y = top + slot * (symbols.length - 1) - slot * 0.3f).size(toneW, slot), contentAlignment = Alignment.Center) {
                    Text(tone.toString(), fontSize = zyFont * 1.6f, color = color, style = zyStyle, modifier = Modifier.wrapContentSize(unbounded = true))
                }
            }
        }
    }
}

// ─────────────── 元件 ───────────────

/** 有厚度的按鈕：下面露出一條比較深的邊 */
fun Modifier.raised(color: Color, shadow: Color, shape: Shape, depth: Dp = 6.dp, enabled: Boolean = true, onClick: () -> Unit): Modifier =
    clip(shape).background(shadow).clickable(enabled = enabled, onClick = onClick).padding(bottom = depth).clip(shape).background(color)

@Composable
fun Icon24(@DrawableRes id: Int, size: Dp, modifier: Modifier = Modifier) {
    Image(painterResource(id), null, modifier.size(size))
}

/** 白色圓角小牌子（上方列用） */
@Composable
fun Chip(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) {
    val h = d(48)
    Row(
        modifier.height(h).widthIn(min = h).clip(CircleShape).background(Color.White)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = h * 0.3f),
        horizontalArrangement = Arrangement.spacedBy(h * 0.14f, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun RoundChip(@DrawableRes icon: Int, onClick: () -> Unit) {
    val h = d(48)
    Box(Modifier.size(h).clip(CircleShape).background(Color.White).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon24(icon, h * 0.56f)
    }
}

@Composable
fun StarChip(n: Int, max: Int? = null) {
    Chip {
        Icon24(R.drawable.ic_star, d(26))
        Text(if (max != null) "$n / $max" else "$n", fontSize = s(20), color = C.Ink, style = BaseText)
    }
}

/** 胖胖的按鈕（白字，下面有深色邊） */
@Composable
fun BigBtn(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    size: TextUnit = s(22),
    textColor: Color = Color.White,
    onClick: () -> Unit,
) {
    val bg = if (enabled) color else C.Grey.copy(alpha = 0.6f)
    Row(
        modifier.heightIn(min = d(64)).raised(bg, lerp(bg, Color.Black, 0.28f), RoundedCornerShape(d(20)), 6.dp, enabled, onClick)
            .padding(horizontal = d(18), vertical = d(8)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(d(8), Alignment.CenterHorizontally),
    ) {
        if (icon != null) Box(Modifier.size(d(34)).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Icon24(icon, d(22)) }
        FitZText(label, size, Modifier.weight(1f, fill = false), color = textColor)
    }
}

private val tilts = listOf(-2f, 1.5f, -1f, 2f)

/** 價格牌：首頁的選單和題目的答案都用這個 */
@Composable
fun PriceTag(
    i: Int,
    modifier: Modifier = Modifier,
    height: Dp = d(120),
    color: Color = C.Tags[i % 4],
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(height * 0.3f, height * 0.3f, 15.dp, 15.dp)
    Box(
        modifier.height(height + 6.dp).graphicsLayer { rotationZ = tilts[i % 4] }
            .raised(color, C.TagShadow, shape, 6.dp, enabled, onClick),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(Modifier.offset(y = height * 0.08f).size(if (height < 90.dp) 9.dp else 12.dp).background(C.Brown, CircleShape))
        Column(
            Modifier.fillMaxWidth().height(height).padding(top = height * 0.18f, start = 6.dp, end = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(height * 0.04f, Alignment.CenterVertically),
            content = content,
        )
    }
}

/** 木頭講桌（下方放價格牌的區域） */
@Composable
fun Desk(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(C.Line))
        Box(Modifier.fillMaxWidth().height(d(10)).background(C.Lip))
        Column(Modifier.fillMaxWidth().background(C.Counter), content = content)
    }
}

/** 黑板 */
@Composable
fun Board(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(d(24))
    Column(
        modifier.clip(shape).background(C.Line).padding(bottom = 6.dp).clip(shape).background(C.Frame).padding(d(9))
            .clip(RoundedCornerShape(d(16))).background(C.Board).padding(d(16)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(d(14), Alignment.CenterVertically),
        content = content,
    )
}

/** 米白色卡片（黑板上放字的牌子） */
@Composable
fun CreamCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(d(22))
    Box(
        modifier.clip(shape).background(Color(0xFFC9B48A)).padding(bottom = 6.dp).clip(shape).background(C.Card).padding(d(16)),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** 說話的泡泡：白底咖啡色框，尖角朝下（tailDown）或朝左 */
fun Modifier.speech(tailDown: Boolean = false): Modifier = drawBehind {
    val b = 3.dp.toPx()
    val tail = 13.dp.toPx()
    val r = CornerRadius(20.dp.toPx())
    val left = if (tailDown) b / 2 else tail
    val right = size.width - b / 2
    val bottom = if (tailDown) size.height - tail else size.height - b / 2
    val body = Path().apply { addRoundRect(RoundRect(Rect(left, b / 2, right, bottom), r)) }
    val tip = Path().apply {
        if (tailDown) {
            val x = size.width * 0.72f
            moveTo(x - 12.dp.toPx(), bottom - 6.dp.toPx()); lineTo(x + 4.dp.toPx(), size.height - b / 2); lineTo(x + 10.dp.toPx(), bottom - 6.dp.toPx()); close()
        } else {
            val y = minOf(size.height * 0.5f, 34.dp.toPx())
            moveTo(left + 6.dp.toPx(), y - 10.dp.toPx()); lineTo(b / 2, y); lineTo(left + 6.dp.toPx(), y + 10.dp.toPx()); close()
        }
    }
    val all = Path.combine(PathOperation.Union, body, tip)
    drawPath(all, Color.White)
    drawPath(all, C.Line, style = Stroke(b, join = StrokeJoin.Round))
}.padding(start = if (tailDown) 8.dp else 21.dp, end = 8.dp, top = 9.dp, bottom = if (tailDown) 22.dp else 9.dp)

/** 半透明底 + 中間一張卡片（設定、過關） */
@Composable
fun Overlay(onDismiss: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0xB82B1206))
            .clickable(remember { MutableInteractionSource() }, indication = null) { onDismiss?.invoke() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(20.dp).widthIn(max = d(440)).fillMaxWidth()
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .background(C.Card, RoundedCornerShape(32.dp)).border(5.dp, C.Frame, RoundedCornerShape(32.dp))
                .verticalScroll(rememberScrollState()).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

/** 進度條：一格一格 */
@Composable
fun Segments(done: Int, total: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.height(d(32)).clip(CircleShape).background(Color.White).padding(d(7)),
        horizontalArrangement = Arrangement.spacedBy(d(5)),
    ) {
        val n = total.coerceAtMost(24)
        val k = if (total == 0) 0 else (done * n + total - 1) / total
        repeat(n) { i ->
            Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(if (i < k) C.Red else C.Tray))
        }
    }
}
