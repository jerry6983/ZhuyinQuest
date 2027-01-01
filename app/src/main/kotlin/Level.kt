package com.xiaobenzhang.zhuyin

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
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.DisposableEffect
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

    // 柴柴的動作：答對歡呼、答錯一起想，過一下會變回老師
    var shiba by mutableStateOf(ShibaMood.Teach)
    var shibaStamp by mutableIntStateOf(0)
        private set

    fun react(face: ShibaMood) {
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
        ctl.shiba = ShibaMood.Teach
    }
    // 三個動作輪流播，換的時候淡入淡出
    androidx.compose.animation.Crossfade(
        ctl.shiba, label = "shiba", animationSpec = androidx.compose.animation.core.tween(140),
        modifier = Modifier.size(width, width * 1.15f).graphicsLayer {
            scaleX = bounce.value; scaleY = bounce.value
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
        },
    ) { mood -> ShibaPic(mood, Modifier.fillMaxSize(), Alignment.BottomCenter) }
}

/** 每個步驟把「黑板上的內容」和「講桌上的按鈕」交給關卡畫面擺放 */
typealias StepFrame = @Composable (board: @Composable ColumnScope.() -> Unit, desk: @Composable () -> Unit) -> Unit

val LocalFrame = staticCompositionLocalOf<StepFrame> { { b, d -> Column { b(); d() } } }

@Composable
fun LevelScreen(
    app: AppState,
    chapter: Chapter,
    levelIndex: Int,
    number: Int,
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
    var article by remember { mutableStateOf<ReadStep?>(null) }
    BackHandler(enabled = article != null) { article = null }
    DisposableEffect(Unit) {
        app.sound.lesson(true)
        onDispose { app.sound.lesson(false) }
    }

    val cfg = LocalConfiguration.current
    val landscape = cfg.screenWidthDp > cfg.screenHeightDp
    val total = level.steps.size
    val step = level.steps.getOrNull(idx)
    val replay = { ctl.run { ctl.say(bubble) } }

    val frame: StepFrame = { board, desk ->
        if (landscape) {
            Row(
                Modifier.fillMaxSize().padding(start = d(18), end = d(18), bottom = d(16)),
                horizontalArrangement = Arrangement.spacedBy(d(20)),
            ) {
                // 左邊：說話框、鈴鈴老師和柴柴
                Column(Modifier.weight(0.72f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    NoteBubble(bubble.text, onReplay = replay)
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        // 老師比柴柴高一截；圖的兩側有留白，所以稍微疊在一起
                        val tall = minOf(maxWidth * 1.14f, maxHeight)
                        val w = tall * 0.5f
                        Box(Modifier.size(minOf(maxWidth, tall * TEACHER_RATIO + w * 0.86f), tall)) {
                            Teacher(ctl.shiba, app.voice.speaking, Modifier.align(Alignment.BottomStart).size(tall * TEACHER_RATIO, tall))
                            Box(Modifier.align(Alignment.BottomEnd)) { ShibaBuddy(ctl, w) }
                        }
                    }
                }
                // 右邊：題目和答案
                Column(Modifier.weight(1.28f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(d(14))) {
                    NoteCard(Modifier.weight(1f).fillMaxWidth()) { BoardContent(board) }
                    desk()
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(horizontal = d(16)).padding(bottom = d(18)), verticalArrangement = Arrangement.spacedBy(d(12))) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(d(8))) {
                    ShibaBuddy(ctl, d(84))
                    NoteBubble(bubble.text, Modifier.weight(1f), replay)
                }
                NoteCard(Modifier.weight(1f).fillMaxWidth()) { BoardContent(board) }
                desk()
            }
        }
    }

    // 四年級以上和課本一樣，課文不標注音（設定關掉注音時全部不標）
    CompositionLocalProvider(LocalZhuyin provides (app.zhuyinOn && chapter.grade <= 3)) {
        Box(Modifier.fillMaxSize().paper()) {
            Column(Modifier.fillMaxSize()) {
                // 上方：離開、進度、第幾關
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = d(16), vertical = d(12)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(d(14)),
                ) {
                    SquareBtn(R.drawable.ic_close) {
                        talker.cancel(); app.ear.cancel(); app.voice.stop(); onExit()
                    }
                    Ticks(idx.coerceAtMost(total), total, Modifier.weight(1f))
                    Text("第 $number 關", fontSize = s(18), color = W.GreenDark, style = BaseText)
                }
                CompositionLocalProvider(LocalFrame provides frame) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (step == null) {
                            ResultView(app, level, mistakes, ctl,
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
                                    is SayStep -> SayView(step, chapter, level, ctl)
                                    is CardStep -> CardView(step, ctl)
                                    is SpeakStep -> SpeakView(step, ctl)
                                    is PickStep -> PickView(step, ctl) { article = level.steps.filterIsInstance<ReadStep>().firstOrNull() }
                                    is TraceStep -> TraceView(step, ctl)
                                    is ReadStep -> ReadView(step, ctl)
                                }
                            }
                        }
                    }
                }
            }
            article?.let { a ->
                Overlay(onDismiss = { article = null }) {
                    Article(a)
                    NoteBtn("回到題目", Modifier.fillMaxWidth(), R.drawable.ic_back, primary = true) { article = null }
                }
            }
        }
    }
}

// ─────────────────────────── 各種步驟 ───────────────────────────

@Composable
private fun StepLayout(board: @Composable ColumnScope.() -> Unit, desk: @Composable () -> Unit) = LocalFrame.current(board, desk)

/** 題目紙卡裡面可以用的高度（寫字板用來決定大小） */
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

/** 下面一排按鈕 */
@Composable
private fun DeskRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(d(12), Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** 紙卡上的小按鈕（再聽一次） */
@Composable
private fun SmallBtn(label: String, icon: Int = R.drawable.ic_voice, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.heightIn(min = 48.dp).clip(shape).background(Color(0xFFFFF3C7)).border(1.5.dp, Color(0xFFD6B64E), shape).clickable(onClick = onClick)
            .padding(start = 12.dp, end = 18.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon24(icon, d(24))
        ZText(label, size = s(18), color = W.Ink)
    }
}

@Composable
private fun SayView(step: SayStep, chapter: Chapter, level: Level, ctl: LevelCtl) {
    LaunchedEffect(Unit) { ctl.run { ctl.say(step.line) } }
    StepLayout(
        board = {
            Box(Modifier.size(d(150)).clip(CircleShape).background(W.Mint2), contentAlignment = Alignment.Center) { Text(chapter.emoji, fontSize = s(82)) }
            ZText(chapter.title, size = s(22), color = W.GreenDark)
            ZText(level.title, size = s(32), color = W.Ink)
        },
        desk = { DeskRow { NoteBtn("下一步", Modifier.weight(1f), R.drawable.ic_next, primary = true) { ctl.next() } } },
    )
}

@Composable
private fun CardView(step: CardStep, ctl: LevelCtl) {
    LaunchedEffect(Unit) { ctl.run { ctl.say(step.line) } }
    StepLayout(
        board = {
            step.sub?.let { Text(it, fontSize = s(22), color = W.GreenDark, style = BaseText) }
            Glyph(step.main, s(124), step.zhuyin, W.Ink)
            if (step.emoji != null || step.word != null) {
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(W.Mint2).padding(horizontal = d(20), vertical = d(6)),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    step.emoji?.let { Text(it, fontSize = s(40)) }
                    step.word?.let { ZText(it, size = s(30), color = W.Ink) }
                }
            }
        },
        desk = {
            DeskRow {
                NoteBtn("再聽一次", Modifier.weight(1f), R.drawable.ic_voice) { ctl.run { ctl.say(step.line) } }
                NoteBtn("下一步", Modifier.weight(1f), R.drawable.ic_next, primary = true) { ctl.next() }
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
                ctl.react(ShibaMood.Cheer)
                app.sound.correct()
                ctl.run { ctl.say("speakGood") }
            } else {
                attempts++
                ctl.react(ShibaMood.Think)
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

    var askParent by remember { mutableStateOf(false) }
    if (askParent) androidx.compose.material3.AlertDialog(
        containerColor = Color(0xFFFFFEF9),
        onDismissRequest = { askParent = false },
        title = { Text("給爸爸媽媽：要用麥克風") },
        text = {
            Text("「唸唸看」會聽小朋友唸得對不對。聲音會交給這台裝置的語音辨識服務（通常是 Google）轉成文字，App 不會錄音存檔，開發者也收不到。\n\n不想使用也可以，選「先不要」就能直接按下一步。")
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { askParent = false; permission.launch(Manifest.permission.RECORD_AUDIO) }) { Text("我是家長，同意") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { askParent = false; denied = true }) { Text("先不要") } },
    )

    StepLayout(
        board = {
            Glyph(step.show, s(116), step.zhuyin, if (good) C.Green else W.Ink)
            if (!available) {
                ZText("這台裝置沒有語音辨識，請按「下一步」繼續", size = s(18), color = W.GreenDark)
            } else if (!good) {
                val listening = app.ear.listening
                val pulse by animateFloatAsState(if (listening) 1f + app.ear.level * 0.25f else 1f, label = "mic")
                Box(
                    Modifier
                        .scale(pulse)
                        .size(d(92))
                        .raised(if (listening) C.RedDark else W.Red, C.RedDark, CircleShape, 6.dp, enabled = !listening) {
                            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                startListening()
                            } else {
                                askParent = true
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(d(56)).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Icon24(R.drawable.ic_mic, d(36)) }
                }
                ZText(
                    if (listening) "老師在聽，請大聲唸出來！" else if (denied) "沒有開麥克風，請大聲唸一次，再按下一步" else "按麥克風，唸給老師聽",
                    size = s(19), color = W.GreenDark,
                )
            } else {
                ZText("唸對了！", size = s(26), color = C.Green)
            }
            heard?.takeIf { it.isNotEmpty() }?.let {
                Text("老師聽到：「$it」", color = W.OffText, fontSize = s(16), style = BaseText)
            }
        },
        desk = {
            DeskRow {
                NoteBtn("聽老師唸", Modifier.weight(1f), R.drawable.ic_voice) { ctl.run { ctl.sound(step.model) } }
                NoteBtn("下一步", Modifier.weight(1f), R.drawable.ic_next, primary = true, enabled = good || !available || denied) { ctl.next() }
            }
        },
    )
}

@Composable
private fun PickView(step: PickStep, ctl: LevelCtl, onArticle: () -> Unit) {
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
            // 選注音的題目，題目上的字不能標注音（會變成給答案）
            val plain = options.any { isZhuyin(it.replace(" ", "")) }
            CompositionLocalProvider(LocalZhuyin provides (LocalZhuyin.current && !plain)) {
                val han = show != null && show.any { it in '\u4e00'..'\u9fff' }
                val long = show != null && show.length > 6
                if (show != null || step.emoji != null) {
                    val body: @Composable () -> Unit = {
                        if (show != null) when {
                            isZhuyin(show) -> ZhuyinVertical(show, s(56), W.Ink)
                            han -> ZText(show, size = if (show.length > 24) s(25) else if (long) s(30) else if (show.length == 1) s(110) else s(48), color = W.Ink)
                            else -> SentenceText(show, if (long || show.contains(' ') && show.length > 5) s(28) else s(44))
                        }
                    }
                    if (long) {
                        step.emoji?.let { Text(it, fontSize = s(52)) }
                        body()
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            step.emoji?.let { Text(it, fontSize = s(62)) }
                            body()
                        }
                    }
                } else {
                    Icon24(R.drawable.ic_voice, d(96))
                }
            }
            val snd = step.sound
            val hint = step.hint
            if (snd != null || hint != null || step.ref) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (snd != null) SmallBtn("再聽一次") { ctl.run { ctl.sound(snd) } }
                    if (hint != null) SmallBtn("唸給我聽") { ctl.run { ctl.sound(hint) } }
                    if (step.ref) SmallBtn("看文章", R.drawable.ic_book, onArticle)
                }
            }
        },
        desk = {
            // 長的答案一列一個，短的排在一起
            val phrase = options.any { it.contains(' ') || !isZhuyin(it) && it.length > 1 }
            val rows = when {
                options.any { it.length > 7 && !isZhuyin(it) } || phrase && isNarrow() && options.any { it.length > 3 } -> options.chunked(1)
                options.size == 4 && isNarrow() -> options.chunked(2)
                else -> listOf(options)
            }
            val low = LocalConfiguration.current.screenHeightDp < 480 // 橫拿的手機
            val h = if (low) (if (rows.size == 1) 72.dp else 48.dp) else if (rows.size == 1) d(104) else if (rows[0].size == 1) d(62) else d(84)
            Column(verticalArrangement = Arrangement.spacedBy(d(10))) {
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(d(12))) {
                        row.forEach { opt ->
                            val isWrong = opt in wrong
                            val isRight = solved && opt == step.answer
                            AnswerCard(
                                if (isRight) Mark.Right else if (isWrong) Mark.Wrong else Mark.None, h, Modifier.weight(1f), !solved && !isWrong,
                                onClick = {
                                    if (opt == step.answer) {
                                        solved = true
                                        ctl.react(ShibaMood.Cheer)
                                        app.sound.correct()
                                        ctl.run {
                                            ctl.say("praise")
                                            delay(250)
                                            ctl.next()
                                        }
                                    } else {
                                        wrong.add(opt)
                                        ctl.react(ShibaMood.Think)
                                        ctl.mistake()
                                        app.sound.wrong()
                                        ctl.run {
                                            ctl.say("wrong")
                                            step.sound?.let { delay(200); ctl.sound(it) }
                                        }
                                    }
                                },
                            ) {
                                val color = if (isWrong) W.OffText else W.Ink
                                when {
                                    opt.length > 1 && opt.any { it in '\u4e00'..'\u9fff' } ->
                                        if (opt.length > 7) ZText(opt, size = s(21), color = color) else FitZText(opt, if (rows[0].size == 1) s(24) else s(30), color = color)
                                    opt.contains(' ') -> Glyph(opt, s(24), color = color)
                                    else -> Glyph(opt, if (rows.size == 1) s(50) else s(40), color = color)
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}

/** 注音句子：空格 ＿ 和方框 ［ ］ 用紅色標出來 */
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
    Text(styled, fontSize = size, lineHeight = size * 1.5f, color = W.Ink, style = BaseText, textAlign = TextAlign.Center)
}

/** 文章：標題 + 一段一段的內文 */
@Composable
private fun Article(step: ReadStep) {
    ZText(step.title, size = s(28), color = W.Red)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(d(12))) {
        step.lines.forEach { l ->
            if (l.any { it in '\u4e00'..'\u9fff' }) ZText(l, Modifier.fillMaxWidth(), size = s(23), color = W.Ink, center = false, quoted = true)
            else Text(keepSyllables(l), fontSize = s(23), lineHeight = s(34), color = W.Ink, style = BaseText)
        }
    }
}

@Composable
private fun ReadView(step: ReadStep, ctl: LevelCtl) {
    LaunchedEffect(Unit) { ctl.run { ctl.say(step.line) } }
    StepLayout(
        board = { Article(step) },
        desk = {
            DeskRow {
                NoteBtn("唸給我聽", Modifier.weight(1f), R.drawable.ic_voice) { ctl.run { ctl.sound(step.passage) } }
                NoteBtn("讀完了", Modifier.weight(1f), R.drawable.ic_next, primary = true) { ctl.next() }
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
                size = s(22), color = W.GreenDark,
            )
            TraceBoard(
                state,
                Modifier
                    .widthIn(max = (LocalBoardHeight.current - d(56)).coerceIn(120.dp, d(420)))
                    .fillMaxWidth(),
            ) { ok ->
                if (ok) {
                    if (state.finished) {
                        ctl.react(ShibaMood.Happy)
                        app.sound.correct()
                        ctl.run { ctl.say("traceDone") }
                    }
                } else if (!app.voice.speaking) {
                    ctl.react(ShibaMood.Think)
                    ctl.run { ctl.say("traceWrong") }
                }
            }
        },
        desk = {
            DeskRow {
                NoteBtn("看示範", Modifier.weight(1f), if (isNarrow()) null else R.drawable.ic_eye) { ctl.run { state.reset(); state.playDemo() } }
                NoteBtn("重寫", Modifier.weight(1f), if (isNarrow()) null else R.drawable.ic_replay) { state.reset() }
                NoteBtn("下一步", Modifier.weight(1f), if (isNarrow()) null else R.drawable.ic_next, primary = true, enabled = state.finished) { ctl.next() }
            }
        },
    )
}

@Composable
private fun ResultView(
    app: AppState,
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
        ctl.react(ShibaMood.Cheer)
        app.sound.correct()
        ctl.run { ctl.say("levelDone") }
    }
    StepLayout(
        board = {
            ZText("過關了！", size = s(48), color = W.Red)
            Stars(stars, s(70))
            ZText(level.title, size = s(24), color = W.Ink)
        },
        desk = {
            DeskRow {
                NoteBtn("選關卡", Modifier.weight(1f), if (isNarrow()) null else R.drawable.ic_list, onClick = onMap)
                NoteBtn("再玩一次", Modifier.weight(1f), if (isNarrow()) null else R.drawable.ic_replay, onClick = onAgain)
                if (onNextLevel != null) NoteBtn("下一關", Modifier.weight(1f), if (isNarrow()) null else R.drawable.ic_next, primary = true, onClick = onNextLevel)
            }
        },
    )
}
