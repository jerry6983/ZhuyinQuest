package com.jerry.zhuyinquest

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/** 首頁：注音教室。上面是黑板，柴柴站在講桌後面，桌上擺著價格牌選單 */
@Composable
fun HomeScreen(
    app: AppState,
    onPlay: (Int, Int) -> Unit,
    onWorld: () -> Unit,
    onList: () -> Unit,
    onBadges: () -> Unit,
    onSettings: () -> Unit,
    onChapter: (Int) -> Unit,
) {
    val welcome = app.content.lines("welcome").firstOrNull() ?: Line("", "")
    LaunchedEffect(app.voice.ready) {
        if (app.voice.ready) app.voice.speak(welcome.tts)
    }
    val total = remember { app.progress.total(app.content) }
    val max = app.content.chapters.sumOf { it.levels.size } * 3
    val today = remember { app.progress.todayCount() }
    val next = remember { app.world.refresh(); app.world.nextTarget() }
    var settings by remember { mutableStateOf(false) }
    BackHandler(enabled = settings) { settings = false }

    val start = { app.voice.stop(); if (next != null) onPlay(next.ci, next.li) else onWorld() }
    val examCh = app.content.chapters.lastIndex

    BoxWithConstraints(Modifier.fillMaxSize().background(C.Sun)) {
        val wide = maxWidth > maxHeight
        val top = d(84)
        if (wide) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().weight(1f).zIndex(1f)) {
                    Boss(app, welcome, Modifier.weight(0.92f).fillMaxHeight().padding(top = top + 8.dp))
                    Column(
                        Modifier.weight(1f).fillMaxHeight().padding(top = top, end = d(20), bottom = d(16)),
                        verticalArrangement = Arrangement.spacedBy(d(14), Alignment.CenterVertically),
                    ) {
                        FitZText("注音國字大冒險", s(46), Modifier.fillMaxWidth())
                        StartButton(next, d(118), Modifier.fillMaxWidth(), start)
                        TaskCard(today, Modifier.fillMaxWidth())
                    }
                }
                Desk {
                    Row(Modifier.fillMaxWidth().padding(top = d(16), bottom = d(18))) {
                        Spacer(Modifier.weight(0.92f))
                        Menu(Modifier.weight(1f).padding(end = d(20)), onWorld, onList, { onChapter(examCh) }, onBadges)
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Spacer(Modifier.height(top + 10.dp))
                FitZText("注音國字大冒險", s(40), Modifier.fillMaxWidth().padding(horizontal = 18.dp))
                Boss(app, welcome, Modifier.fillMaxWidth().weight(1f).zIndex(1f))
                Desk {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        StartButton(next, d(104), Modifier.fillMaxWidth(), start)
                        TaskCard(today, Modifier.fillMaxWidth())
                        Menu(Modifier.fillMaxWidth(), onWorld, onList, { onChapter(examCh) }, onBadges)
                    }
                }
            }
        }

        // 黑板 + 上方的小牌子
        Chalkboard(top)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = d(18)).padding(top = d(14)),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StarChip(total, max)
            Spacer(Modifier.weight(1f))
            val ch = next?.chapter ?: app.content.chapters.first()
            Chip(onClick = onList) {
                ZText(if (isNarrow()) ch.short else "第${app.content.chapters.indexOf(ch) + 1}站 ${ch.short}", size = s(17))
                Icon24(R.drawable.ic_down, d(18))
            }
            RoundChip(R.drawable.ic_gear) { settings = true }
        }

        if (!app.voice.hasTaiwanVoice && !app.voice.usingRecordedVoice) {
            Text(
                "這台裝置沒有「中文（台灣）」語音，請到 設定 > 文字轉語音 安裝。",
                color = Color.White, fontSize = s(13), style = BaseText,
                modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp).clip(RoundedCornerShape(12.dp)).background(C.Red).padding(8.dp),
            )
        }

        if (settings) Overlay(onDismiss = { settings = false }) {
            ZText("設定", size = s(28))
            SettingRow(R.drawable.ic_book, "注音", app.zhuyinOn) { app.toggleZhuyin() }
            SettingRow(R.drawable.ic_music, "音樂", app.sound.musicOn) { app.sound.toggleMusic() }
            SettingRow(R.drawable.ic_voice, "老師的聲音、進度", null) { settings = false; onSettings() }
            BigBtn("好了", C.Green, Modifier.fillMaxWidth()) { settings = false }
        }
    }
}

/** 黑板（會延伸到最上面），用粉筆寫著 ㄅㄆㄇㄈ */
@Composable
private fun Chalkboard(h: Dp) {
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(h).background(C.Board), contentAlignment = Alignment.Center) {
            if (!isNarrow()) Text(
                "ㄅ  ㄆ  ㄇ  ㄈ", color = C.Chalk, fontSize = s(36), style = BaseText,
                modifier = Modifier.alpha(0.9f).padding(top = 4.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(d(8)).background(C.Frame))
        Box(Modifier.fillMaxWidth().height(3.dp).background(C.Line))
    }
}

/** 講桌後面的柴柴老師，旁邊有說話泡泡 */
@Composable
private fun Boss(app: AppState, welcome: Line, modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "boss")
    val breathe by t.animateFloat(0.985f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathe")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        SpeechBubble(
            welcome.text,
            Modifier.fillMaxWidth().padding(start = d(18), end = d(18), top = 6.dp),
            tailDown = true,
            onReplay = { app.voice.speak(welcome.tts) },
        )
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).clipToBounds(), contentAlignment = Alignment.BottomCenter) {
            val bh = maxHeight // 裡面的 Box 不能直接用 maxHeight
            val circle = maxOf(maxHeight * 1.08f, maxWidth * 0.9f)
            val w = minOf(maxWidth * 0.86f, maxHeight * 0.98f)
            Box(Modifier.offset(y = bh * 0.14f).requiredSize(circle).background(C.SunLight, CircleShape))
            Image(
                painterResource(R.drawable.pic_shiba_boss), "柴柴",
                Modifier.offset(y = 6.dp + w * 0.022f).size(w, w * 1.005f)
                    .graphicsLayer { scaleY = breathe; transformOrigin = TransformOrigin(0.5f, 1f) },
            )
        }
    }
}

/** 紅色大按鈕：直接進到下一個要挑戰的關卡 */
@Composable
private fun StartButton(next: WorldNode?, h: Dp, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(h + 9.dp).raised(C.Red, C.RedDark, RoundedCornerShape(h * 0.27f), 9.dp, onClick = onClick).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(h * 0.16f, Alignment.CenterHorizontally),
    ) {
        Icon24(R.drawable.ic_play_white, h * 0.42f)
        Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(h * 0.05f)) {
            FitZText("開始冒險", s(40), color = Color.White, center = false)
            val sub = if (next != null) "${next.chapter.short} 第 ${next.li + 1} 關 ${next.level.title}" else "全部過關了！再去地圖逛逛"
            FitZText(sub, s(19), color = Color.White, center = false)
        }
    }
}

@Composable
private fun TaskCard(today: Int, modifier: Modifier) {
    val done = today >= 1
    Row(
        modifier.background(Color.White, RoundedCornerShape(20.dp)).border(3.dp, C.Line, RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ZText(if (done) "今天任務完成了！" else "今天任務：完成 1 關", size = s(19))
        Box(Modifier.weight(1f).height(d(14)).clip(CircleShape).background(C.Tray)) {
            Box(Modifier.fillMaxWidth(if (done) 1f else 0.06f).fillMaxHeight().clip(CircleShape).background(C.Green))
        }
        if (done) Icon24(R.drawable.ic_star, d(26))
    }
}

@Composable
private fun Menu(modifier: Modifier, onWorld: () -> Unit, onList: () -> Unit, onExam: () -> Unit, onBadges: () -> Unit) {
    val h = d(112)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(
            Triple("冒險地圖", R.drawable.ic_map, onWorld), Triple("關卡清單", R.drawable.ic_list, onList),
            Triple("考卷練習", R.drawable.ic_paper, onExam), Triple("我的獎章", R.drawable.ic_medal, onBadges),
        ).forEachIndexed { i, (label, icon, go) ->
            PriceTag(i, Modifier.weight(1f), height = h, onClick = go) {
                Icon24(icon, h * 0.34f)
                FitZText(label, s(17), Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun SettingRow(icon: Int, label: String, on: Boolean?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(d(58)).clip(RoundedCornerShape(18.dp)).background(C.Tray)
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon24(icon, d(28))
        Spacer(Modifier.width(12.dp))
        ZText(label, size = s(20), center = false)
        Spacer(Modifier.weight(1f))
        if (on == null) Icon24(R.drawable.ic_back, d(22), Modifier.graphicsLayer { scaleX = -1f })
        else {
            val x by animateDpAsState(if (on) 26.dp else 0.dp, label = "switch")
            Box(Modifier.size(60.dp, 34.dp).background(if (on) C.Green else C.Grey, CircleShape).padding(4.dp)) {
                Box(Modifier.offset(x = x).size(26.dp).background(Color.White, CircleShape))
            }
        }
    }
}

/** 上方列：返回鍵 + 白色標題牌子 + 右邊的東西 */
@Composable
fun PageBar(title: String, onBack: () -> Unit, end: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = d(18), vertical = d(12)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RoundChip(R.drawable.ic_back, onBack)
        Chip { ZText(title, size = s(22)) }
        Spacer(Modifier.weight(1f))
        end()
    }
}

// ─────────────────────────── 獎章 ───────────────────────────

class Badge(val emoji: String, val title: String, val desc: String, val earned: Boolean)

fun badges(app: AppState): List<Badge> {
    val p = app.progress
    val ch = app.content.chapters
    val total = p.total(app.content)
    val max = ch.sumOf { it.levels.size } * 3
    val list = mutableListOf(
        Badge("🌱", "第一步", "完成第一個關卡", total > 0),
        Badge("⭐", "十顆星", "收集 10 顆星星", total >= 10),
        Badge("🌟", "三十顆星", "收集 30 顆星星", total >= 30),
        Badge("💫", "六十顆星", "收集 60 顆星星", total >= 60),
        Badge("👑", "星星大王", "收集全部 $max 顆星星", total >= max),
    )
    ch.forEach { c ->
        list.add(Badge(c.emoji, "${c.short}畢業", "完成${c.title}全部關卡", c.levels.all { p.stars(it.id) > 0 }))
    }
    list.add(Badge("🏅", "完美三星", "任何一章全部拿到三顆星", ch.any { c -> c.levels.all { p.stars(it.id) == 3 } }))
    list.add(Badge("📅", "今天好認真", "一天內完成 3 關", p.todayCount() >= 3))
    list.add(Badge("🔥", "連續三天", "連續 3 天都有過關", p.bestStreak() >= 3))
    list.add(Badge("🏆", "連續一週", "連續 7 天都有過關", p.bestStreak() >= 7))
    return list
}

/** 我的獎章：像貼紙簿一樣 */
@Composable
fun BadgeScreen(app: AppState, onBack: () -> Unit) {
    val list = remember { badges(app) }
    val got = list.count { it.earned }
    BoxWithConstraints(Modifier.fillMaxSize().background(C.Cream)) {
        val cols = if (maxWidth >= 900.dp) 5 else if (maxWidth >= 600.dp) 4 else 3
        Column(Modifier.fillMaxSize()) {
            PageBar("我的獎章", onBack) { StarChip(got, list.size) }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = d(18), vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                list.chunked(cols).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEachIndexed { i, b ->
                            Column(
                                Modifier.weight(1f)
                                    .background(if (b.earned) C.Card else C.Tray.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                                    .border(3.dp, if (b.earned) C.Frame else C.Lip.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (b.earned) Text(b.emoji, fontSize = s(40))
                                else Box(Modifier.size(d(54)), contentAlignment = Alignment.Center) { Icon24(R.drawable.ic_lock, d(34), Modifier.alpha(0.5f)) }
                                ZText(b.title, size = s(17), color = if (b.earned) C.Ink else C.Ink.copy(alpha = 0.5f))
                                Text(b.desc, color = C.Brown, fontSize = s(12), style = BaseText, textAlign = TextAlign.Center)
                            }
                        }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
