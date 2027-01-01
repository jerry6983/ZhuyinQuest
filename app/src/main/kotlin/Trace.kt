package com.xiaobenzhang.zhuyin

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

/** 描寫筆順的狀態 */
class TraceState(val strokes: List<List<Offset>>) {
    /** 示範動畫：0 ~ 筆畫數 */
    val demo = Animatable(0f)
    var showingDemo by mutableStateOf(false)
    val done = mutableStateListOf<Int>()
    val ink = mutableStateListOf<Offset>()
    val current: Int get() = done.size
    val finished: Boolean get() = done.size >= strokes.size

    suspend fun playDemo() {
        showingDemo = true
        demo.snapTo(0f)
        demo.animateTo(strokes.size.toFloat(), tween(900 * strokes.size, easing = LinearEasing))
        showingDemo = false
        demo.snapTo(0f)
    }

    fun reset() {
        done.clear()
        ink.clear()
    }
}

private fun dist(a: Offset, b: Offset) = hypot(a.x - b.x, a.y - b.y)

private fun distToSeg(p: Offset, a: Offset, b: Offset): Float {
    val ab = b - a
    val len2 = ab.x * ab.x + ab.y * ab.y
    if (len2 == 0f) return dist(p, a)
    val t = (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / len2).coerceIn(0f, 1f)
    return dist(p, Offset(a.x + ab.x * t, a.y + ab.y * t))
}

private fun distToLine(p: Offset, line: List<Offset>) =
    line.zipWithNext().minOf { (a, b) -> distToSeg(p, a, b) }

private fun length(line: List<Offset>) = line.zipWithNext().sumOf { (a, b) -> dist(a, b).toDouble() }.toFloat()

/** 判斷小朋友這一筆是否寫對：起點、終點、方向、貼近程度 */
fun strokeOk(user: List<Offset>, stroke: List<Offset>): Boolean {
    if (user.size < 3) return false
    val len = length(stroke)
    val tolEnd = (len * 0.45f).coerceIn(12f, 22f)
    if (dist(user.first(), stroke.first()) > tolEnd) return false
    if (dist(user.last(), stroke.last()) > tolEnd + 4f) return false
    val avg = user.map { distToLine(it, stroke) }.average()
    if (avg > 11) return false
    return length(user) >= len * 0.5f
}

/** 取一筆畫的前 frac 部分 */
private fun partial(line: List<Offset>, frac: Float): List<Offset> {
    if (frac >= 1f) return line
    if (frac <= 0f) return emptyList()
    val target = length(line) * frac
    val out = mutableListOf(line.first())
    var acc = 0f
    for ((a, b) in line.zipWithNext()) {
        val seg = dist(a, b)
        if (acc + seg >= target) {
            val t = (target - acc) / seg
            out.add(Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t))
            return out
        }
        acc += seg
        out.add(b)
    }
    return out
}

private fun DrawScope.polyline(points: List<Offset>, unit: Float, color: Color, width: Float, effect: PathEffect? = null) {
    if (points.size < 2) return
    val p = Path().apply {
        moveTo(points[0].x * unit, points[0].y * unit)
        points.drop(1).forEach { lineTo(it.x * unit, it.y * unit) }
    }
    drawPath(p, color, style = Stroke(width * unit, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect))
}

/** 寫字板：田字格 + 描紅 + 手指書寫 */
@Composable
fun TraceBoard(
    state: TraceState,
    modifier: Modifier = Modifier,
    onStroke: (ok: Boolean) -> Unit,
) {
    val userPath = remember { mutableStateListOf<Offset>() }
    Box(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(W.Paper)
            .border(2.dp, Color(0xFF7D9F80), RoundedCornerShape(12.dp)),
    ) {
        Canvas(
            Modifier
                .aspectRatio(1f)
                .pointerInput(state) {
                    val toUnit = { o: Offset -> Offset(o.x / size.width * 100f, o.y / size.height * 100f) }
                    detectDragGestures(
                        onDragStart = { o ->
                            userPath.clear()
                            if (!state.finished && !state.showingDemo) userPath.add(toUnit(o))
                        },
                        onDrag = { change, _ ->
                            if (!state.finished && !state.showingDemo) userPath.add(toUnit(change.position))
                        },
                        onDragEnd = {
                            if (!state.finished && !state.showingDemo && userPath.size > 1) {
                                val ok = strokeOk(userPath.toList(), state.strokes[state.current])
                                if (ok) state.done.add(state.current)
                                onStroke(ok)
                            }
                            userPath.clear()
                        },
                        onDragCancel = { userPath.clear() },
                    )
                },
        ) {
            val u = size.width / 100f
            // 田字格
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
            drawLine(Color(0xFFC8D9C5), Offset(50 * u, 0f), Offset(50 * u, size.height), 2f, pathEffect = dash)
            drawLine(Color(0xFFC8D9C5), Offset(0f, 50 * u), Offset(size.width, 50 * u), 2f, pathEffect = dash)

            val ink = W.Ink
            val hint = Color(0xFFDCE6D8)
            // 描紅底稿
            state.strokes.forEach { polyline(it, u, hint, 9f) }

            if (state.showingDemo) {
                val v = state.demo.value
                state.strokes.forEachIndexed { i, st ->
                    polyline(partial(st, (v - i).coerceIn(0f, 1f)), u, Pal.Purple, 9f)
                }
            } else {
                state.done.forEach { polyline(state.strokes[it], u, ink, 9f) }
                if (!state.finished) {
                    val st = state.strokes[state.current]
                    polyline(st, u, W.GreenDark.copy(alpha = 0.8f), 3f, PathEffect.dashPathEffect(floatArrayOf(14f, 12f)))
                    // 起點圓點 + 筆畫編號方向箭頭
                    drawCircle(Pal.Green, 4.2f * u, Offset(st[0].x * u, st[0].y * u))
                    drawCircle(Color.White, 1.6f * u, Offset(st[0].x * u, st[0].y * u))
                    val end = st.last()
                    drawCircle(W.Red.copy(alpha = 0.5f), 2.4f * u, Offset(end.x * u, end.y * u))
                }
                polyline(userPath.toList(), u, Pal.Blue, 7f)
            }
        }
    }
}
