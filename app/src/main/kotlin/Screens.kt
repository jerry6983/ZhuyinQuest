package com.jerry.zhuyinquest

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** 畫面：0 首頁、1 地圖、2 關卡、3 設定 */
@Composable
fun App(app: AppState) {
    val cfg = LocalConfiguration.current
    val scale = if (cfg.smallestScreenWidthDp >= 600) 1.3f else 1f
    var screen by rememberSaveable { mutableIntStateOf(0) }
    var chapterIdx by rememberSaveable { mutableIntStateOf(0) }
    var levelIdx by rememberSaveable { mutableIntStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }
    var listMode by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = screen != 0) {
        app.voice.stop(); app.ear.cancel()
        screen = if (screen == 2) 1 else 0
        refresh++
    }

    val goPlay = { c: Int, l: Int -> chapterIdx = c; levelIdx = l; screen = 2 }
    CompositionLocalProvider(
        LocalScale provides scale,
        LocalZhuyin provides app.zhuyinOn,
        androidx.compose.material3.LocalTextStyle provides BaseText,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(C.Board)
                .systemBarsPadding(),
        ) {
            when (screen) {
                0 -> HomeScreen(
                    app,
                    onPlay = goPlay,
                    onWorld = { listMode = false; screen = 1 },
                    onList = { listMode = true; screen = 1 },
                    onBadges = { screen = 4 },
                    onSettings = { screen = 3 },
                    onChapter = { ci ->
                        app.world.refresh()
                        app.world.chapterTarget(ci)?.let { app.world.jumpTo(it.ci, it.li) }
                        listMode = false
                        screen = 1
                    },
                )
                4 -> BadgeScreen(app, onBack = { screen = 0 })
                1 -> if (listMode) {
                    MapScreen(app, refresh, onBack = { screen = 0 }, onWorld = { listMode = false }, onPlay = goPlay)
                } else {
                    WorldScreen(app, refresh, onHome = { screen = 0 }, onList = { listMode = true }, onPlay = goPlay)
                }
                2 -> {
                    val chapter = app.content.chapters[chapterIdx]
                    val hasNext = levelIdx + 1 < chapter.levels.size
                    androidx.compose.runtime.key(chapterIdx, levelIdx) {
                        LevelScreen(
                            app, chapter, levelIdx,
                            onExit = { app.world.jumpTo(chapterIdx, levelIdx); screen = 1; refresh++ },
                            onNextLevel = if (hasNext) ({ levelIdx += 1 }) else null,
                        )
                    }
                }
                else -> SettingsScreen(app, onBack = { screen = 0 })
            }
        }
    }
}

/** 關卡清單：每一站一張卡片，關卡是價格牌 */
@Composable
fun MapScreen(app: AppState, refresh: Int, onBack: () -> Unit, onWorld: () -> Unit, onPlay: (Int, Int) -> Unit) {
    val cfg = LocalConfiguration.current
    val perRow = when {
        cfg.screenWidthDp >= 900 -> 6
        cfg.screenWidthDp >= 600 -> 4
        else -> 3
    }
    val total = remember(refresh) { app.progress.total(app.content) }
    Column(Modifier.fillMaxSize().background(C.Cream)) {
        PageBar("關卡清單", onBack) {
            StarChip(total, if (isNarrow()) null else app.content.chapters.sumOf { it.levels.size } * 3)
            if (isNarrow()) RoundChip(R.drawable.ic_map, onWorld) else Chip(onClick = onWorld) { Icon24(R.drawable.ic_map, d(24)); ZText("冒險地圖", size = s(17)) }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(app.content.chapters.size) { ci ->
                val ch = app.content.chapters[ci]
                Column(
                    Modifier
                        .widthIn(max = d(820))
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(C.Line)
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(C.Card)
                        .border(3.dp, C.Frame, RoundedCornerShape(26.dp)),
                ) {
                    Row(
                        Modifier.fillMaxWidth().background(C.Board).padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(ch.emoji, fontSize = s(34))
                        Column(Modifier.weight(1f)) {
                            ZText("第${ci + 1}站 ${ch.title}", size = s(22), color = C.Chalk, center = false)
                            Text(ch.subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = s(14), style = BaseText)
                        }
                        val got = ch.levels.sumOf { app.progress.stars(it.id) + 0 * refresh }
                        Row(
                            Modifier.clip(CircleShape).background(Color.White).padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon24(R.drawable.ic_star, d(20))
                            Text("$got/${ch.levels.size * 3}", color = C.Ink, fontSize = s(16), style = BaseText)
                        }
                    }
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        ch.levels.indices.chunked(perRow).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                row.forEach { li ->
                                    LevelNode(
                                        number = li + 1,
                                        title = ch.levels[li].title,
                                        stars = app.progress.stars(ch.levels[li].id),
                                        unlocked = app.progress.unlocked(ch, li),
                                        modifier = Modifier.weight(1f),
                                    ) { onPlay(ci, li) }
                                }
                                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelNode(
    number: Int,
    title: String,
    stars: Int,
    unlocked: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    PriceTag(
        number - 1, modifier, height = d(118),
        color = if (unlocked) C.Tags[(number - 1) % 4] else Color(0xFFD8C7A8),
        enabled = unlocked, onClick = onClick,
    ) {
        if (unlocked) Text("$number", color = C.Ink, fontSize = s(30), style = BaseText, lineHeight = s(30))
        else Icon24(R.drawable.ic_lock, d(30))
        FitZText(title, s(14), Modifier.fillMaxWidth(), color = if (unlocked) C.Ink else C.Brown)
        Stars(stars, s(16))
    }
}

@Composable
fun SettingsScreen(app: AppState, onBack: () -> Unit) {
    val voices = remember(app.voice.ready) { app.voice.taiwanVoices() }
    var current by remember(app.voice.ready) { mutableStateOf(app.voice.currentVoiceName()) }
    var rate by remember { mutableFloatStateOf(app.voice.rate) }
    var confirmReset by remember { mutableStateOf(false) }
    val sample = app.content.lines("welcome").firstOrNull()?.tts ?: "你好"

    Column(Modifier.fillMaxSize().background(C.Cream)) {
        PageBar("設定（給爸媽）", onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Section("老師的聲音") {
                if (app.voice.usingRecordedVoice) {
                    Text("已使用預先錄好的高品質女聲；沒有錄到的句子才用下面的手機語音。", color = Pal.Soft, fontSize = s(14))
                }
                if (voices.isEmpty()) {
                    Text(
                        "找不到「中文（台灣）」語音。請到手機的 設定 > 協助工具 > 文字轉語音，選 Google 語音服務並下載中文（台灣）。",
                        color = Pal.Red, fontSize = s(15),
                    )
                }
                voices.forEachIndexed { i, v ->
                    val selected = v.name == current
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) C.Tray else Color.Transparent)
                            .clickable {
                                app.voice.chooseVoice(v.name)
                                current = v.name
                                app.voice.speak(sample)
                            }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier.size(d(24)).clip(CircleShape).background(Color.White).border(3.dp, if (selected) C.Green else C.Grey, CircleShape).padding(5.dp),
                        ) { if (selected) Box(Modifier.fillMaxSize().clip(CircleShape).background(C.Green)) }
                        Column(Modifier.weight(1f)) {
                            Text("聲音 ${i + 1}${if (v.name.contains("ctc")) "（建議：女聲）" else ""}", color = Pal.Ink, fontSize = s(17), style = BaseText)
                            Text(v.name + if (v.isNetworkConnectionRequired) "・需要網路" else "", color = Pal.Soft, fontSize = s(12))
                        }
                        Icon24(R.drawable.ic_voice, d(24))
                    }
                }
                Text("點一下就會試聽並選用。請選一個女生的聲音。", color = Pal.Soft, fontSize = s(13))
            }
            Section("說話速度") {
                Slider(
                    value = rate,
                    onValueChange = { rate = it },
                    onValueChangeFinished = { app.voice.rate = rate; app.voice.speak(sample) },
                    valueRange = 0.6f..1.2f,
                    colors = SliderDefaults.colors(thumbColor = C.Red, activeTrackColor = C.Red, inactiveTrackColor = C.Tray),
                )
                Text(if (rate < 0.8f) "慢慢的" else if (rate < 1.0f) "剛剛好" else "快一點", color = Pal.Soft, fontSize = s(14))
            }
            Section("背景音樂") {
                SettingRow(R.drawable.ic_music, "音樂", app.sound.musicOn) { app.sound.toggleMusic() }
            }
            Section("注音") {
                SettingRow(R.drawable.ic_book, "國字旁邊標注音", app.zhuyinOn) { app.toggleZhuyin() }
            }
            Section("語音辨識") {
                Text(
                    if (app.ear.available()) "可以使用（小朋友唸的時候需要麥克風權限）" else "這台裝置沒有語音辨識，「唸唸看」的題目會直接出現「下一步」",
                    color = Pal.Ink, fontSize = s(15),
                )
            }
            Section("學習進度") {
                BigBtn("清除全部進度", C.Red, size = s(18)) { confirmReset = true }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("清除全部進度？") },
            text = { Text("所有關卡的星星都會歸零，無法復原。") },
            confirmButton = { TextButton(onClick = { app.progress.reset(); confirmReset = false }) { Text("清除", color = Pal.Red) } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(C.Card, RoundedCornerShape(22.dp))
            .border(3.dp, C.Frame, RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, color = C.Ink, fontSize = s(21), style = BaseText)
        content()
    }
}
