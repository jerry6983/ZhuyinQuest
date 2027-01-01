package com.xiaobenzhang.zhuyin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

const val GRADE_NAMES = "一二三四五六"
fun gradeName(g: Int) = "${GRADE_NAMES[g - 1]}年級"

/** 選關卡：上面選年級，下面一個單元一張紙卡 */
@Composable
fun GradeScreen(app: AppState, refresh: Int, onBack: () -> Unit, onWorld: () -> Unit, onPro: () -> Unit, onPlay: (Int, Int) -> Unit) {
    var grade by rememberSaveable { mutableIntStateOf(app.grade) }
    val open = app.canPlay(grade)
    val units = remember(grade) { app.content.ofGrade(grade) }
    val stars = remember(refresh, grade) { units.map { (_, c) -> c.levels.map { app.progress.stars(it.id) } } }
    // 下一個要挑戰的關卡
    val next = remember(refresh, grade) {
        units.indices.firstNotNullOfOrNull { u -> units[u].value.levels.indices.firstOrNull { stars[u][it] == 0 && app.progress.unlocked(units[u].value, it) }?.let { u to it } }
    }
    val list = rememberLazyListState()
    LaunchedEffect(grade) { list.scrollToItem(if (open) next?.first ?: 0 else 0) }
    val cols = if (LocalConfiguration.current.screenWidthDp >= 900) 2 else 1

    Column(Modifier.fillMaxSize().paper()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = d(16), vertical = d(12)),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(d(10)),
        ) {
            SquareBtn(R.drawable.ic_back, onClick = onBack)
            ZText("選關卡", Modifier.weight(1f), size = s(26), color = W.Ink)
            Row(
                Modifier.height(d(46)).clip(RoundedCornerShape(d(14))).background(Color(0xFFFFF6CF)).border(1.5.dp, Color(0xFFE7C85D), RoundedCornerShape(d(14))).padding(horizontal = d(12)),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(d(6)),
            ) {
                Icon24(R.drawable.ic_star, d(22))
                Text("${stars.sumOf { it.sum() }}", fontSize = s(20), color = W.Ink, style = BaseText)
            }
            SquareBtn(R.drawable.ic_map) { if (open) { app.chooseGrade(grade); onWorld() } else onPro() }
        }
        // 年級分頁
        Row(Modifier.fillMaxWidth().padding(horizontal = d(14)), horizontalArrangement = Arrangement.spacedBy(d(4)), verticalAlignment = Alignment.Bottom) {
            for (g in 1..6) {
                val on = g == grade
                val shape = RoundedCornerShape(topStart = d(12), topEnd = d(12))
                Column(
                    Modifier.weight(1f).height(d(56)).clip(shape).background(if (on) W.Mint2 else W.Paper)
                        .border(1.5.dp, if (on) Color(0xFF6D9975) else W.Rule, shape)
                        .clickable { grade = g; if (app.canPlay(g)) app.chooseGrade(g) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Text(gradeName(g), fontSize = s(if (isNarrow()) 14 else 18), color = if (on) W.Ink else W.OffText, style = BaseText, maxLines = 1)
                    if (!app.canPlay(g)) Text(
                        "PRO", fontSize = s(10), color = W.Red, style = BaseText, lineHeight = s(12),
                        modifier = Modifier.padding(top = 2.dp).border(1.dp, W.Red.copy(alpha = 0.7f), RoundedCornerShape(5.dp)).padding(horizontal = 5.dp),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(W.Green))
        LazyColumn(
            Modifier.fillMaxSize(), state = list,
            contentPadding = PaddingValues(d(16)), verticalArrangement = Arrangement.spacedBy(d(14)), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!open) item {
                NoteBtn("解鎖 PRO 版，一起玩${gradeName(grade)}", Modifier.widthIn(max = d(560)).fillMaxWidth(), R.drawable.ic_lock_dark, primary = true, onClick = onPro)
            }
            val rows = units.indices.chunked(cols)
            items(rows.size) { r ->
                Row(Modifier.widthIn(max = d(1000)).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(d(14))) {
                    rows[r].forEach { u ->
                        UnitCard(app, u, units[u], stars[u], open, if (next?.first == u) next.second else -1, Modifier.weight(1f)) { li ->
                            if (open) { app.chooseGrade(grade); onPlay(units[u].index, li) } else onPro()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitCard(app: AppState, u: Int, item: IndexedValue<Chapter>, stars: List<Int>, open: Boolean, current: Int, modifier: Modifier, onPlay: (Int) -> Unit) {
    val ch = item.value
    val shape = RoundedCornerShape(d(17), d(17), d(8), d(8))
    Column(modifier.clip(shape).background(Color(0xFFF8FBF3)).border(1.5.dp, W.Line, shape).padding(d(12)), verticalArrangement = Arrangement.spacedBy(d(10))) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(d(8))) {
            Text(ch.emoji, fontSize = s(24))
            FitZText(ch.title, s(21), Modifier.weight(1f), color = W.Ink, center = false)
            Text("${u * 5 + 1}–${u * 5 + 5}", fontSize = s(15), color = W.OffText, style = BaseText)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(d(7)), verticalAlignment = Alignment.Bottom) {
            ch.levels.indices.forEach { li ->
                val free = open && app.progress.unlocked(ch, li)
                LevelCell(u * 5 + li + 1, ch.levels[li].title, stars[li], free, li == current && open, Modifier.weight(1f), d(96)) { if (free || !open) onPlay(li) }
            }
        }
    }
}

@Composable
private fun LevelCell(n: Int, title: String, stars: Int, free: Boolean, current: Boolean, modifier: Modifier, h: Dp, onClick: () -> Unit) {
    val shape = RoundedCornerShape(d(11), d(11), d(5), d(5))
    val bg = if (!free) W.Off else if (current) Color(0xFFFFF4C9) else if (stars > 0) Color(0xFFF8F1E7) else W.Paper
    val line = if (!free) W.OffLine else if (current) Color(0xFFD4A923) else if (stars > 0) Color(0xFFD1B99A) else W.Line
    Box(modifier) {
        Column(
            Modifier.fillMaxWidth().height(h).clip(shape).background(bg).border(if (current) 2.5.dp else 1.5.dp, line, shape).clickable(onClick = onClick).padding(horizontal = 3.dp, vertical = d(7)),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("$n", fontSize = s(24), color = if (free) W.Ink else W.OffText, style = BaseText, lineHeight = s(26))
            if (!isNarrow()) Text(title, fontSize = s(11), lineHeight = s(13), color = if (free) W.GreenDark else W.OffText, style = BaseText, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            when {
                stars > 0 -> Row(
                    Modifier.rotate(-8f).clip(CircleShape).border(1.5.dp, W.Red, CircleShape).background(W.Paper).padding(horizontal = 5.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    repeat(stars) { androidx.compose.foundation.Image(painterResource(R.drawable.ic_star_flat), null, Modifier.size(d(11)), colorFilter = ColorFilter.tint(W.Red)) }
                }
                !free -> Icon24(R.drawable.ic_lock_dark, d(20))
                else -> Box(Modifier.size(d(18)))
            }
        }
        if (current) Box(
            Modifier.offset((-5).dp, (-7).dp).size(d(25)).clip(CircleShape).background(W.Gold).border(2.dp, W.Paper, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon24(R.drawable.ic_pencil, d(15)) }
    }
}
