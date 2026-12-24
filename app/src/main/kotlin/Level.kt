package com.jerry.zhuyinquest

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.alpha
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 一次只做一件說話的事：開始新的就取消舊的 */
class Talker(private val scope: CoroutineScope) {
    private var job: Job? = null
    fun run(block: suspend CoroutineScope.() -> Unit) {
        job?.cancel()
        job = scope.launch(block = block)
    }

    fun cancel() {
        job?.cancel()
        job = null
    }
}

/** 關卡裡每個步驟共用的控制器 */
class LevelCtl(
    val app: AppState,
    val talker: Talker,
    private val setBubble: (Line) -> Unit,
    private val onNext: () -> Unit,
    private val onMistake: () -> Unit,
) {
    suspend fun say(line: Line) {
        setBubble(line)
        app.voice.say(line.tts)
    }

    suspend fun say(key: String): Unit = say(app.content.random(key))

    suspend fun sound(tts: String): Unit = app.voice.say(tts)

    fun run(block: suspend CoroutineScope.() -> Unit) = talker.run(block)

    fun next() {
        talker.cancel()
        app.voice.stop()
        onNext()
    }

    fun mistake() = onMistake()

    // 柴柴的表情：答對開心、答錯驚訝，過一下會變回原本的笑臉
    var shiba by mutableStateOf(R.drawable.pic_shiba_teacher)
    var shibaStamp by mutableIntStateOf(0)
        private set

    fun react(face: Int) {
        shiba = face
        shibaStamp++
    }
}

@Composable
fun ShibaBuddy(ctl: LevelCtl, width: androidx.compose.ui.unit.Dp) {
    val bounce = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(ctl.shibaStamp) {
        if (ctl.shibaStamp == 0) return@LaunchedEffect
        bounce.snapTo(1.12f)
        bounce.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.35f, stiffness = 300f))
        delay(1400)
        ctl.shiba = R.drawable.pic_shiba_teacher
    }
    Image(
        painterResource(ctl.shiba), contentDescription = "柴柴",
        modifier = Modifier
            .size(width, width * 1.15f)
            .graphicsLayer {
                scaleX = bounce.value; scaleY = bounce.value
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
            },
    )
}

/** 每個步驟把「黑板上的內容」和「講桌上的按鈕」交給關卡畫面擺放 */
typealias StepFrame = @Composable (board: @Composable ColumnScope.() -> Unit, desk: @Composable () -> Unit) -> Unit

val LocalFrame = staticCompositionLocalOf<StepFrame> { { b, d -> Column { b(); d() } } }

@Composable
fun LevelScreen(
    app: AppState,
    chapter: Chapter,
    levelIndex: Int,
    onExit: () -> Unit,
    onNextLevel: (() -> Unit)?,
) {
    val level = chapter.levels[levelIndex]
    var idx by remember { mutableIntStateOf(0) }
    var mistakes by remember { mutableIntStateOf(0) }
    var bubble by remember { mutableStateOf(level.steps.first().line) }
    var round by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val talker = remember { Talker(scope) }
    val ctl = remember(round) {
        LevelCtl(app, talker, { bubble = it }, { idx++ }, { mistakes++ })
    }

    val cfg = LocalConfiguration.current
    val landscape = cfg.screenWidthDp > cfg.screenHeightDp
    val total = level.steps.size
    val step = level.steps.getOrNull(idx)
    val replay = { ctl.run { ctl.say(bubble) } }

    val frame: StepFrame = { board, desk ->
        if (landscape) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.weight(1f).fillMaxWidth().padding(start = d(18), end = d(18), bottom = d(12)),
                    horizontalArrangement = Arrangement.spacedBy(d(18)),
                ) {
                    Board(Modifier.weight(1.2f).fillMaxHeight()) {
                        BoardContent(board)
                    }
                    Column(Modifier.weight(0.8f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        SpeechBubble(bubble.text, Modifier.fillMaxWidth(), tailDown = true, onReplay = replay)
                        Spacer(Modifier.weight(1f))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Teacher(d(96), app.voice.speaking)
                            ShibaBuddy(ctl, d(190))
                        }
                    }
                }
                Desk { Box(Modifier.fillMaxWidth().padding(horizontal = d(18), vertical = d(14)), contentAlignment = Alignment.Center) { desk() } }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.Bottom) {
                    ShibaBuddy(ctl, d(78))
                    SpeechBubble(bubble.text, Modifier.weight(1f).padding(bottom = 8.dp), onReplay = replay)
                }
                Board(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    BoardContent(board)
                }
                Desk { Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) { desk() } }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(C.Cream)) {
        // 上方：離開、進度、關卡名稱
        Row(
            Modifier.fillMaxWidth().padding(horizontal = d(18), vertical = d(12)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RoundChip(R.drawable.ic_close) {
                talker.cancel(); app.ear.cancel(); app.voice.stop(); onExit()
            }
            Segments(idx.coerceAtMost(total), total, Modifier.weight(1f))
            Chip { ZText("${chapter.short} 第${levelIndex + 1}關", size = s(17)) }
        }
        CompositionLocalProvider(LocalFrame provides frame) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (step == null) {
                    ResultView(app, chapter, level, mistakes, ctl,
                        onMap = onExit,
                        onAgain = {
                            idx = 0; mistakes = 0; round++
                            bubble = level.steps.first().line
                        },
                        onNextLevel = onNextLevel,
                    )
                } else {
                    key(round, idx) {
                        when (step) {
                            is SayStep -> SayView(step, chapter, ctl)
                            is CardStep -> CardView(step, ctl)
                            is SpeakStep -> SpeakView(step, ctl)
                            is PickStep -> PickView(step, ctl)
                            is TraceStep -> TraceView(step, ctl)
                            is ReadStep -> ReadView(step, ctl)
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────── 各種步驟 ───────────────────────────

@Composable
private fun StepLayout(board: @Composable ColumnScope.() -> Unit, desk: @Composable () -> Unit) = LocalFrame.current(board, desk)

/** 黑板裡面可以用的高度（寫字板用來決定大小） */
private val LocalBoardHeight = staticCompositionLocalOf { 400.dp }

@Composable
private fun BoardContent(board: @Composable ColumnScope.() -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight
        CompositionLocalProvider(LocalBoardHeight provides h) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(d(14), Alignment.CenterVertically),
                content = board,
            )
        }
    }
}

/** 講桌上一排按鈕 */
@Composable
private fun DeskRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.widthIn(max = d(760)).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(d(14), Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** 黑板上的白色小按鈕（再聽一次） */
@Composable
private fun ChalkButton(label: String, onClick: () -> Unit) {
    Row(
        Modifier.raised(Color.White, C.BoardDark, RoundedCornerShape(50), 5.dp, onClick = onClick).padding(start = 12.dp, end = 18.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon24(R.drawable.ic_voice, d(26))
        ZText(label, size = s(19))
    }
}

@Composable
private fun SayView(step: SayStep, chapter: Chapter, ctl: LevelCtl) {
    LaunchedEffect(Unit) { ctl.run { ctl.say(step.line) } }
    StepLayout(
        board = {
            Box(
                Modifier.size(d(170)).clip(CircleShape).background(C.BoardDark),
                contentAlignment = Alignment.Center,
            ) { Text(chapter.emoji, fontSize = s(92)) }
            ZText(chapter.title, size = s(30), color = C.Chalk)
        },
        desk = { DeskRow { BigBtn("下一步", C.Green, Modifier.widthIn(min = d(260)), icon = R.drawable.ic_next) { ctl.next() } } },
    )
}

@Composable
private fun CardView(step: CardStep, ctl: LevelCtl) {
    LaunchedEffect(Unit) { ctl.run { ctl.say(step.line) } }
    StepLayout(
        board = {
            step.sub?.let { Text(it, fontSize = s(22), color = C.Chalk, style = BaseText) }
            CreamCard(Modifier.widthIn(min = d(220), max = d(440))) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Glyph(step.main, s(120), step.zhuyin)
                    if (step.emoji != null || step.word != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            step.emoji?.let { Text(it, fontSize = s(46)) }
                            step.word?.let { Text(it, fontSize = s(32), color = C.Ink, style = BaseText) }
                        }
                    }
                }
            }
        },
        desk = {
            DeskRow {
                BigBtn("再聽一次", C.Blue, Modifier.weight(1f), icon = R.drawable.ic_voice) { ctl.run { ctl.say(step.line) } }
                BigBtn("下一步", C.Green, Modifier.weight(1f), icon = R.drawable.ic_next) { ctl.next() }
            }
        },
    )
}

@Composable
private fun SpeakView(step: SpeakStep, ctl: LevelCtl) {
    val app = ctl.app
    val ctx = LocalContext.current
    var attempts by remember { mutableIntStateOf(0) }
    var heard by remember { mutableStateOf<String?>(null) }
    var good by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    val available = remember { app.ear.available() }

    fun startListening() {
        ctl.talker.cancel()
        app.voice.stop()
        app.sound.duck(true)
        heard = null
        app.ear.listen { results ->
            app.sound.duck(false)
            heard = results.firstOrNull().orEmpty()
            if (Ear.matches(results, step.accept, step.lenient)) {
                good = true
                ctl.react(R.drawable.pic_shiba_star)
                app.sound.correct()
                ctl.run { ctl.say("speakGood") }
            } else {
                attempts++
                ctl.react(R.drawable.pic_shiba_shock)
                if (attempts >= 2) {
                    // 示範一次，但還是要小朋友自己唸對才能繼續
                    ctl.run { ctl.say("speakGiveUp"); delay(200); ctl.sound(step.model) }
                } else {
                    ctl.run { ctl.say("speakRetry") }
                }
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startListening() else {
            denied = true
            ctl.run { ctl.say("micNeed") }
        }
    }

    LaunchedEffect(Unit) { ctl.run { ctl.say(step.line) } }

    StepLayout(
        board = {
            CreamCard(Modifier.widthIn(min = d(200))) {
                Glyph(step.show, s(116), step.zhuyin, if (good) C.Green else C.Ink)
            }
            if (!available) {
                ZText("這台裝置沒有語音辨識，請按「下一步」繼續", size = s(18), color = C.Chalk)
            } else if (!good) {
                val listening = app.ear.listening
                val pulse by animateFloatAsState(if (listening) 1f + app.ear.level * 0.25f else 1f, label = "mic")
                Box(
                    Modifier
                        .scale(pulse)
                        .size(d(92))
                        .raised(if (listening) C.RedDark else C.Red, C.BoardDark, CircleShape, 6.dp, enabled = !listening) {
                            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                startListening()
                            } else {
                                permission.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(d(56)).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Icon24(R.drawable.ic_mic, d(36)) }
                }
                ZText(
                    if (listening) "老師在聽，請大聲唸出來！" else if (denied) "需要麥克風權限" else "按麥克風，唸給老師聽",
                    size = s(19), color = C.Chalk,
                )
            } else {
                ZText("唸對了！", size = s(26), color = C.Chalk)
            }
            heard?.takeIf { it.isNotEmpty() }?.let {
                Text("老師聽到：「$it」", color = Color.White.copy(alpha = 0.8f), fontSize = s(16), style = BaseText)
            }
        },
        desk = {
            DeskRow {
                BigBtn("聽老師唸", C.Blue, Modifier.weight(1f), icon = R.drawable.ic_voice) { ctl.run { ctl.sound(step.model) } }
                BigBtn("下一步", C.Green, Modifier.weight(1f), icon = R.drawable.ic_next, enabled = good || !available || denied) { ctl.next() }
            }
        },
    )
}

@Composable
private fun PickView(step: PickStep, ctl: LevelCtl) {
    val app = ctl.app
    val options = remember { step.options.shuffled() }
    val wrong = remember { mutableStateListOf<String>() }
    var solved by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        ctl.run {
            ctl.say(step.line)
            step.sound?.let { delay(250); ctl.sound(it) }
        }
    }

    StepLayout(
        board = {
            val show = step.show
            val longShow = show != null && (show.length > 8 || show.contains(' ') && show.length > 5)
            if (show != null || step.emoji != null) {
                CreamCard(Modifier.widthIn(min = d(200), max = d(640))) {
                    if (longShow) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            step.emoji?.let { Text(it, fontSize = s(56)) }
                            SentenceText(show!!)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            step.emoji?.let { Text(it, fontSize = s(64)) }
                            show?.let {
                                if (isZhuyin(it)) ZhuyinVertical(it, s(50)) else SentenceText(it, s(44))
                            }
                        }
                    }
                }
            } else {
                Text("？", color = C.Sun, fontSize = s(110), style = BaseText)
            }
            val snd = step.sound
            val hint = step.hint
            if (snd != null || hint != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (snd != null) ChalkButton("再聽一次") { ctl.run { ctl.sound(snd) } }
                    if (hint != null) ChalkButton("唸給我聽") { ctl.run { ctl.sound(hint) } }
                }
            }
        },
        desk = {
            DeskRow {
                options.forEachIndexed { i, opt ->
                    val isWrong = opt in wrong
                    val isRight = solved && opt == step.answer
                    val phrase = opt.contains(' ') || opt.length > 3 && !isZhuyin(opt)
                    PriceTag(
                        i,
                        Modifier.weight(1f).widthIn(max = if (phrase) d(260) else d(190)).alpha(if (isWrong) 0.55f else 1f),
                        height = d(118),
                        color = when {
                            isRight -> Color(0xFF8FD776)
                            isWrong -> Color(0xFFD8C7A8)
                            else -> C.Tags[i % 4]
                        },
                        enabled = !solved && !isWrong,
                        onClick = {
                            if (opt == step.answer) {
                                solved = true
                                ctl.react(R.drawable.pic_shiba_star)
                                app.sound.correct()
                                ctl.run {
                                    ctl.say("praise")
                                    delay(250)
                                    ctl.next()
                                }
                            } else {
                                wrong.add(opt)
                                ctl.react(R.drawable.pic_shiba_shock)
                                ctl.mistake()
                                app.sound.wrong()
                                ctl.run {
                                    ctl.say("wrong")
                                    step.sound?.let { delay(200); ctl.sound(it) }
                                }
                            }
                        },
                    ) {
                        Glyph(opt, if (phrase) s(24) else s(50), color = if (isWrong) C.Brown else C.Ink)
                    }
                }
            }
        },
    )
}

/** 句子：空格 ＿ 和方框 ［ ］ 用紅色標出來 */
@Composable
private fun SentenceText(raw: String, size: androidx.compose.ui.unit.TextUnit = s(30)) {
    val text = keepSyllables(raw)
    val styled = androidx.compose.ui.text.buildAnnotatedString {
        var inBox = false
        text.forEach { ch ->
            val mark = ch == '＿' || ch == '［' || ch == '］' || inBox
            if (ch == '［') inBox = true
            if (ch == '］') inBox = false
            if (mark) {
                pushStyle(androidx.compose.ui.text.SpanStyle(color = C.Red))
                append(if (ch == '＿') "（　）" else ch.toString())
                pop()
            } else {
                append(ch)
            }
        }
    }
    Text(styled, fontSize = size, lineHeight = size * 1.5f, color = C.Ink, style = BaseText, textAlign = TextAlign.Center)
}

@Composable
private fun ReadView(step: ReadStep, ctl: LevelCtl) {
    LaunchedEffect(Unit) { ctl.run { ctl.say(step.line) } }
    StepLayout(
        board = {
            CreamCard(Modifier.widthIn(min = d(260), max = d(600))) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZText(step.title, size = s(28), color = C.Red)
                    step.lines.forEach { ZText(it, size = s(24), center = false) }
                }
            }
        },
        desk = {
            DeskRow {
                BigBtn("唸給我聽", C.Blue, Modifier.weight(1f), icon = R.drawable.ic_voice) { ctl.run { ctl.sound(step.passage) } }
                BigBtn("讀完了", C.Green, Modifier.weight(1f), icon = R.drawable.ic_next) { ctl.next() }
            }
        },
    )
}

@Composable
private fun TraceView(step: TraceStep, ctl: LevelCtl) {
    val app = ctl.app
    val state = remember { TraceState(step.strokes) }

    LaunchedEffect(Unit) {
        ctl.run {
            ctl.say(step.line)
            ctl.say("demo")
            state.playDemo()
            ctl.say("yourTurn")
        }
    }

    StepLayout(
        board = {
            ZText(
                if (state.finished) "完成了！" else "第 ${state.current + 1} 畫，共 ${step.strokes.size} 畫",
                size = s(22), color = C.Chalk,
            )
            TraceBoard(
                state,
                Modifier
                    .widthIn(max = (LocalBoardHeight.current - d(56)).coerceIn(120.dp, d(420)))
                    .fillMaxWidth(),
            ) { ok ->
                if (ok) {
                    if (state.finished) {
                        ctl.react(R.drawable.pic_shiba_happy)
                        app.sound.correct()
                        ctl.run { ctl.say("traceDone") }
                    }
                } else if (!app.voice.speaking) {
                    ctl.react(R.drawable.pic_shiba_shock)
                    ctl.run { ctl.say("traceWrong") }
                }
            }
        },
        desk = {
            DeskRow {
                BigBtn("看示範", C.Board, Modifier.weight(1f), icon = if (isNarrow()) null else R.drawable.ic_eye, size = s(20)) { ctl.run { state.reset(); state.playDemo() } }
                BigBtn("重寫", C.Blue, Modifier.weight(1f), icon = if (isNarrow()) null else R.drawable.ic_replay, size = s(20)) { state.reset() }
                BigBtn("下一步", C.Green, Modifier.weight(1f), icon = if (isNarrow()) null else R.drawable.ic_next, enabled = state.finished, size = s(20)) { ctl.next() }
            }
        },
    )
}

@Composable
private fun ResultView(
    app: AppState,
    chapter: Chapter,
    level: Level,
    mistakes: Int,
    ctl: LevelCtl,
    onMap: () -> Unit,
    onAgain: () -> Unit,
    onNextLevel: (() -> Unit)?,
) {
    val stars = when {
        mistakes <= 1 -> 3
        mistakes <= 4 -> 2
        else -> 1
    }
    LaunchedEffect(Unit) {
        app.progress.save(level.id, stars)
        app.progress.recordFinish()
        ctl.react(R.drawable.pic_shiba_star)
        app.sound.correct()
        ctl.run { ctl.say("levelDone") }
    }
    StepLayout(
        board = {
            ZText("過關了！", size = s(48), color = C.Chalk)
            Stars(stars, s(70))
            ZText(level.title, size = s(24), color = Color.White)
        },
        desk = {
            DeskRow {
                BigBtn("地圖", C.Blue, Modifier.weight(1f), icon = if (isNarrow()) null else R.drawable.ic_map, onClick = onMap)
                BigBtn("再玩一次", C.Board, Modifier.weight(1f), icon = if (isNarrow()) null else R.drawable.ic_replay, onClick = onAgain)
                if (onNextLevel != null) BigBtn("下一關", C.Red, Modifier.weight(1f), icon = if (isNarrow()) null else R.drawable.ic_next, onClick = onNextLevel)
            }
        },
    )
}
