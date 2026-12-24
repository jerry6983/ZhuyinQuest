# -*- coding: utf-8 -*-
"""
注音國字大冒險 — 內容產生器
產生 app/src/main/assets/content.json（全部關卡、對話、筆順）
以及 tools/voice_lines.json（所有要唸的句子，給 Azure 語音腳本用）。

display 文字 = 畫面上顯示（含注音符號）
tts 文字     = 實際唸出來的句子（注音符號換成同音字，語音引擎才唸得準）
"""
import hashlib, json, os, random

random.seed(20261107)
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
TEACHER = "鈴鈴老師"

voice_lines = {}


def key(tts):
    return hashlib.md5(tts.encode("utf-8")).hexdigest()[:16]


def line(text, tts=None):
    tts = tts or text
    voice_lines[key(tts)] = tts
    return {"text": text, "tts": tts}


def sound(tts):
    voice_lines[key(tts)] = tts
    return tts


# ───────────── 注音符號 ─────────────
# 符號, 唸法用的字, 辨識可接受的同音字, 例詞, 例詞中的字, emoji, 寬鬆辨識
SYM = {
 "ㄅ": ("玻", "波玻播撥剝伯博薄脖柏跛簸", "爸爸", "爸", "👨", False),
 "ㄆ": ("坡", "坡潑頗婆破迫珀", "葡萄", "葡", "🍇", False),
 "ㄇ": ("摸", "摸模磨膜魔抹末墨默莫陌", "貓咪", "貓", "🐱", False),
 "ㄈ": ("佛", "佛", "飛機", "飛", "✈️", True),
 "ㄉ": ("得", "得德的地", "大象", "大", "🐘", True),
 "ㄊ": ("特", "特忑", "兔子", "兔", "🐰", True),
 "ㄋ": ("訥", "呢訥哪", "牛奶", "牛", "🥛", True),
 "ㄌ": ("勒", "了樂勒肋", "老虎", "老", "🐯", True),
 "ㄍ": ("哥", "哥歌鴿割格個各隔閣", "鴿子", "鴿", "🕊️", False),
 "ㄎ": ("科", "科棵顆殼咳可渴克刻客課", "咖啡", "咖", "☕", False),
 "ㄏ": ("喝", "喝合和河荷盒賀何呵", "河馬", "河", "🦛", False),
 "ㄐ": ("機", "機雞基擊急級極集幾己記季寄即及積", "小雞", "雞", "🐔", False),
 "ㄑ": ("七", "七期妻欺漆其奇騎旗起氣汽器棋", "氣球", "氣", "🎈", False),
 "ㄒ": ("西", "西希吸稀溪席習洗喜系細戲息", "西瓜", "西", "🍉", False),
 "ㄓ": ("知", "知之隻支汁直值植紙指只止至志制治", "蜘蛛", "蜘", "🕷️", False),
 "ㄔ": ("吃", "吃池遲持尺齒赤翅斥癡", "車子", "車", "🚗", False),
 "ㄕ": ("詩", "詩師獅施濕十石時實食使始是事市士世室", "獅子", "獅", "🦁", False),
 "ㄖ": ("日", "日", "熱狗", "熱", "🌭", True),
 "ㄗ": ("資", "資姿子紫字自", "嘴巴", "嘴", "👄", False),
 "ㄘ": ("疵", "疵詞磁瓷辭此次刺", "草莓", "草", "🍓", False),
 "ㄙ": ("絲", "絲司思私斯死四寺似撕", "雨傘", "傘", "☂️", False),
 "ㄧ": ("衣", "衣一醫依移姨疑椅以意義易億伊", "衣服", "衣", "👕", False),
 "ㄨ": ("烏", "烏屋污無吳五午舞物霧誤武", "烏龜", "烏", "🐢", False),
 "ㄩ": ("迂", "迂於魚餘雨語與玉遇預育淤", "小魚", "魚", "🐟", False),
 "ㄚ": ("啊", "啊阿", "阿公", "阿", "👴", True),
 "ㄛ": ("喔", "喔哦噢", "公雞喔喔叫", "喔", "🐓", True),
 "ㄜ": ("鵝", "鵝額俄餓惡呃", "天鵝", "鵝", "🦢", True),
 "ㄝ": ("欸", "欸誒耶", "椰子", "椰", "🥥", True),
 "ㄞ": ("哀", "哀挨唉愛礙矮艾", "愛心", "愛", "❤️", False),
 "ㄟ": ("誒", "欸誒", "杯子", "杯", "🥤", True),
 "ㄠ": ("凹", "凹熬襖奧傲", "書包", "包", "🎒", True),
 "ㄡ": ("歐", "歐鷗偶嘔藕", "海鷗", "鷗", "🐦", False),
 "ㄢ": ("安", "安鞍按案暗岸", "飯", "飯", "🍚", False),
 "ㄣ": ("恩", "恩嗯", "門", "門", "🚪", True),
 "ㄤ": ("骯", "骯昂盎", "小羊", "羊", "🐑", True),
 "ㄥ": ("鞥", "", "燈", "燈", "💡", True),
 "ㄦ": ("兒", "而兒耳爾二", "耳朵", "耳", "👂", False),
}

PRAISE = ["答對了！好棒！", "太厲害了！", "完全正確！", "你好聰明喔！", "哇，答得真好！"]
WRONG = ["再想想看喔！", "差一點點，再試一次！"]
SPEAK_GOOD = ["唸得好棒！", "好標準喔！", "說得真清楚！"]
SPEAK_RETRY = ["老師沒聽清楚，再唸一次好嗎？"]
SPEAK_GIVEUP = ["沒關係，跟著老師再唸一次，下次會更好！"]
MIC_NEED = ["要先允許使用麥克風，老師才聽得到你喔！"]
TRACE_DONE = ["寫得真漂亮！", "好棒，字寫完了！"]
TRACE_WRONG = ["照著虛線，從圓點開始寫喔！"]
LEVEL_DONE = ["恭喜你完成這一關！"]
DEMO = ["先看老師寫一次。"]
YOUR_TURN = ["換你寫寫看！"]

common = {k: [line(t) for t in v] for k, v in {
    "praise": PRAISE, "wrong": WRONG, "speakGood": SPEAK_GOOD, "speakRetry": SPEAK_RETRY,
    "speakGiveUp": SPEAK_GIVEUP, "micNeed": MIC_NEED, "traceDone": TRACE_DONE,
    "traceWrong": TRACE_WRONG, "levelDone": LEVEL_DONE, "demo": DEMO, "yourTurn": YOUR_TURN,
}.items()}
common["welcome"] = [line(f"嗨！我是{TEACHER}，一起來學注音和國字吧！")]


def say(text, tts=None):
    return {"t": "say", **line(text, tts)}


def pick(prompt, answer, options, prompt_tts=None, sound_tts=None, show=None, emoji=None, big=True):
    s = {"t": "pick", **line(prompt, prompt_tts), "answer": answer, "options": options}
    if sound_tts:
        s["sound"] = sound(sound_tts)
    if show:
        s["show"] = show
    if emoji:
        s["emoji"] = emoji
    return s


def speak(prompt, show, accept, model_tts, lenient=False, prompt_tts=None, zhuyin=None):
    s = {"t": "speak", **line(prompt, prompt_tts), "show": show, "accept": accept,
         "model": sound(model_tts), "lenient": lenient}
    if zhuyin:
        s["zhuyin"] = zhuyin
    return s


def card(main, text, tts, word=None, emoji=None, zhuyin=None, sub=None):
    s = {"t": "card", "main": main, **line(text, tts)}
    for k, v in (("word", word), ("emoji", emoji), ("zhuyin", zhuyin), ("sub", sub)):
        if v:
            s[k] = v
    return s


def others(pool, ans, n=2):
    cand = [p for p in pool if p != ans]
    random.shuffle(cand)
    return [ans] + cand[:n]


# ───────────── 第 1、2 章：注音符號 ─────────────
def symbol_level(lid, title, syms, intro, outro, pool):
    steps = [say(*intro) if isinstance(intro, tuple) else say(intro)]
    for s in syms:
        c, acc, word, wch, emo, lenient = SYM[s]
        steps.append(card(s, f"{s}，{word}的「{wch}」", f"{c}，{word}的{wch}", word=word, emoji=emo))
        steps.append(speak(f"換你唸唸看：{s}", s, acc + c, c, lenient, prompt_tts=f"換你唸唸看，{c}"))
    quiz = list(syms)
    random.shuffle(quiz)
    for s in quiz:
        c = SYM[s][0]
        steps.append(pick("仔細聽，是哪一個符號？", s, others(pool, s), sound_tts=c))
    quiz2 = list(syms)
    random.shuffle(quiz2)
    for s in quiz2:
        _, _, word, wch, emo, _ = SYM[s]
        steps.append(pick(f"「{word}」的「{wch}」，是哪一個符號開頭？", s, others(pool, s),
                          prompt_tts=f"{word}的{wch}，是哪一個符號開頭？", show=word, emoji=emo))
    steps.append(say(outro))
    return {"id": lid, "title": title, "steps": steps}


INITIALS = list("ㄅㄆㄇㄈㄉㄊㄋㄌㄍㄎㄏㄐㄑㄒㄓㄔㄕㄖㄗㄘㄙ")
FINALS = list("ㄧㄨㄩㄚㄛㄜㄝㄞㄟㄠㄡㄢㄣㄤㄥㄦ")

ch1_groups = [
    ("ㄅㄆㄇㄈ", "第一座烽火台",
     (f"嗨！我是{TEACHER}，這是我的好朋友柴柴！我們要坐熱氣球環遊世界七大奇景，一路把弄丟的注音符號找回來。第一站是中國的萬里長城！",),
     "找到 ㄅㄆㄇㄈ 了！烽火台亮起來了！"),
    ("ㄉㄊㄋㄌ", "城牆上的石階", "長城的石階上藏著四個符號，我們一階一階往上找！", "石階上的符號都找到了！"),
    ("ㄍㄎㄏ", "山谷瞭望台", "山谷裡的瞭望台有三個符號，柴柴聞到它們的味道了！", "柴柴好厲害，全部找到了！"),
    ("ㄐㄑㄒ", "雲霧中的城樓", "雲霧飄過城樓，三個符號躲在雲裡面。", "雲散開了，符號都回來了！"),
    ("ㄓㄔㄕㄖ", "彎彎的城牆", "這四個符號要捲起舌頭來唸，就像長城一樣彎彎的！", "你是捲舌小高手！"),
    ("ㄗㄘㄙ", "長城的盡頭", "最後三個符號在長城的盡頭，唸的時候舌頭平平的。", "聲母全部找回來了！我們飛往下一個奇景吧！"),
]
ch2_groups = [
    ("ㄧㄨㄩ", "紅色岩壁", "熱氣球降落在約旦的佩特拉古城，紅色的岩壁好漂亮！先學三個好朋友：ㄧ、ㄨ、ㄩ。", "ㄧㄨㄩ 學會了，岩壁上的門打開了！"),
    ("ㄚㄛㄜㄝ", "窄窄的峽谷", "穿過窄窄的峽谷，嘴巴張大唸唸看！", "峽谷裡傳來回音，說你唸得真好！"),
    ("ㄞㄟㄠㄡ", "駱駝隊", "騎上駱駝，學四個會變化的韻母。", "駱駝帶我們到寶庫前面了！"),
    ("ㄢㄣㄤㄥㄦ", "古城寶庫", "寶庫裡的韻母帶有鼻音，聽起來嗡嗡的。", "韻母全部學會了，你是注音小達人！"),
]


def tts_fix(text):
    # 句子中的注音符號換成唸法用的字；連續符號之間加頓號
    out, prev = [], False
    for ch in text:
        if ch in SYM:
            if prev:
                out.append("、")
            out.append(SYM[ch][0])
            prev = True
        else:
            prev = False
            out.append(ch)
    return "".join(out)


chapters = []
lv = []
for i, (g, title, intro, outro) in enumerate(ch1_groups):
    intro_t = intro[0] if isinstance(intro, tuple) else intro
    lv.append(symbol_level(f"c1l{i+1}", title, list(g), (intro_t, tts_fix(intro_t)), outro if not any(c in SYM for c in outro) else outro, INITIALS))
chapters.append({"id": "c1", "title": "萬里長城", "short": "長城", "emoji": "🏯", "subtitle": "中國・注音聲母", "color": "#5E9E5A", "levels": lv})

# 修正：outro 裡含有注音符號的，tts 改用唸法字
def fix_say_steps(levels):
    for l in levels:
        for s in l["steps"]:
            if s["t"] == "say" and any(ch in SYM for ch in s["text"]) and s["tts"] == s["text"]:
                voice_lines.pop(key(s["tts"]), None)
                s["tts"] = tts_fix(s["text"])
                voice_lines[key(s["tts"])] = s["tts"]

lv = []
for i, (g, title, intro, outro) in enumerate(ch2_groups):
    lv.append(symbol_level(f"c2l{i+1}", title, list(g), (intro, tts_fix(intro)), outro, FINALS))
chapters.append({"id": "c2", "title": "佩特拉古城", "short": "佩特拉", "emoji": "🏜️", "subtitle": "約旦・韻母和介音", "color": "#C8664A", "levels": lv})
fix_say_steps(chapters[0]["levels"] + chapters[1]["levels"])

# ───────────── 第 3 章：聲調 ─────────────
TONE_SETS = [
    ("ㄇㄚ", ["媽", "麻", "馬", "罵"], ["媽媽", "芝麻", "小馬", "罵人"]),
    ("ㄧ", ["衣", "姨", "椅", "意"], ["衣服", "阿姨", "椅子", "意思"]),
    ("ㄅㄚ", ["八", "拔", "把", "爸"], ["八個", "拔河", "把手", "爸爸"]),
    ("ㄊㄤ", ["湯", "糖", "躺", "燙"], ["喝湯", "糖果", "躺下", "好燙"]),
]
TMARK = ["", "ˊ", "ˇ", "ˋ"]
TNAME = ["一聲", "二聲", "三聲", "四聲"]
TDESC = ["平平的", "往上揚", "先降再升", "往下降"]


def tone_opts(base):
    return [base + m for m in TMARK]


steps = [say("熱氣球飛到秘魯的馬丘比丘，這座天空之城在高高的山上。注音有四個聲調，就像爬山一樣有高有低，我們用「ㄇㄚ」來練習！", "熱氣球飛到秘魯的馬丘比丘，這座天空之城在高高的山上。注音有四個聲調，就像爬山一樣有高有低，我們用媽來練習！")]
base, chars, words = TONE_SETS[0]
for t in range(4):
    steps.append(card(base + TMARK[t], f"{TNAME[t]}{TDESC[t]}：{chars[t]}，{words[t]}的{chars[t]}",
                      f"{TNAME[t]}{TDESC[t]}，{chars[t]}，{words[t]}的{chars[t]}", word=words[t], sub=TNAME[t]))
steps.append(card("˙ㄇㄚ", "還有輕聲，輕輕短短的：嗎，好嗎的嗎", "還有輕聲，輕輕短短的，嗎，好嗎的嗎", word="好嗎", sub="輕聲"))
order = list(range(4)); random.shuffle(order)
for t in order:
    steps.append(pick("仔細聽，是第幾聲？", base + TMARK[t], tone_opts(base), sound_tts=chars[t]))
for t in range(4):
    steps.append(speak(f"唸唸看：{chars[t]}", chars[t], {"媽": "媽", "麻": "麻", "馬": "馬", "罵": "罵"}[chars[t]] + "媽麻馬罵嗎",
                       chars[t], False, prompt_tts=f"唸唸看，{chars[t]}", zhuyin=base + TMARK[t]))
steps.append(say("你已經會分辨四個聲調了，好厲害！"))
lv = [{"id": "c3l1", "title": "天空之城", "steps": steps}]

steps = [say("山上的羊駝會發出不同的聲調，聽聽看是第幾聲！")]
qs = []
for base, chars, words in TONE_SETS[1:]:
    for t in range(4):
        qs.append((base, chars, words, t))
random.shuffle(qs)
for base, chars, words, t in qs[:10]:
    steps.append(pick(f"「{words[t]}」的「{chars[t]}」，是哪一個？", base + TMARK[t], tone_opts(base),
                      prompt_tts=f"{words[t]}的{chars[t]}，是哪一個？", sound_tts=chars[t], show=words[t]))
steps.append(say("羊駝開心地跳起來，聲調你全都聽對了！"))
lv.append({"id": "c3l2", "title": "羊駝的梯田", "steps": steps})
chapters.append({"id": "c3", "title": "馬丘比丘", "short": "馬丘比丘", "emoji": "🦙", "subtitle": "秘魯・四個聲調和輕聲", "color": "#4F9A8E", "levels": lv})

# ───────────── 第 4 章：拼讀 ─────────────
# 注音(含聲調), 拆開的符號, 字, 同音字, 例詞, emoji
SYL = {
 "ㄅㄚ": (["ㄅ", "ㄚ"], "八", "八巴吧爸拔把霸疤芭", "八個", "8️⃣"),
 "ㄇㄚ": (["ㄇ", "ㄚ"], "媽", "媽麻馬罵嗎碼螞", "媽媽", "👩"),
 "ㄉㄚ": (["ㄉ", "ㄚ"], "搭", "搭答打大達", "搭車", "🚌"),
 "ㄊㄚ": (["ㄊ", "ㄚ"], "他", "他她它塔踏", "他們", "🧒"),
 "ㄏㄨ": (["ㄏ", "ㄨ"], "呼", "呼虎湖胡壺戶護糊蝴", "呼吸", "🌬️"),
 "ㄍㄨ": (["ㄍ", "ㄨ"], "姑", "姑古谷骨鼓故顧孤菇", "姑姑", "👩‍🦰"),
 "ㄇㄠ": (["ㄇ", "ㄠ"], "貓", "貓毛帽冒矛茂", "小貓", "🐱"),
 "ㄈㄟ": (["ㄈ", "ㄟ"], "飛", "飛非肥費廢菲啡", "飛機", "✈️"),
 "ㄇㄚˇ": (["ㄇ", "ㄚ", "ˇ"], "馬", "媽麻馬罵嗎碼螞", "小馬", "🐴"),
 "ㄏㄨˇ": (["ㄏ", "ㄨ", "ˇ"], "虎", "呼虎湖胡壺戶護糊蝴", "老虎", "🐯"),
 "ㄌㄨˋ": (["ㄌ", "ㄨ", "ˋ"], "路", "路鹿陸爐露錄魯", "馬路", "🛣️"),
 "ㄋㄧˇ": (["ㄋ", "ㄧ", "ˇ"], "你", "你泥尼逆膩擬", "你好", "👋"),
 "ㄏㄨㄚ": (["ㄏ", "ㄨ", "ㄚ"], "花", "花華畫話滑划化", "花朵", "🌸"),
 "ㄐㄧㄚ": (["ㄐ", "ㄧ", "ㄚ"], "家", "家加夾假價架佳嘉", "我的家", "🏠"),
 "ㄒㄧㄚ": (["ㄒ", "ㄧ", "ㄚ"], "蝦", "蝦下夏嚇瞎俠峽", "蝦子", "🦐"),
 "ㄍㄨㄚ": (["ㄍ", "ㄨ", "ㄚ"], "瓜", "瓜掛刮寡卦", "西瓜", "🍉"),
 "ㄧㄚ": (["ㄧ", "ㄚ"], "鴨", "鴨牙壓啞雅亞呀芽", "鴨子", "🦆"),
 "ㄒㄩㄝˇ": (["ㄒ", "ㄩ", "ㄝ", "ˇ"], "雪", "雪學靴血穴削薛", "下雪", "❄️"),
}


def parts_tts(parts):
    return "、".join(SYM[p][0] for p in parts if p in SYM)


def parts_text(parts):
    return " ＋ ".join(p if p in SYM else {"ˇ": "三聲", "ˋ": "四聲", "ˊ": "二聲"}[p] for p in parts)


def spell_level(lid, title, syls, intro, outro):
    steps = [say(intro, tts_fix(intro))]
    for z in syls:
        parts, ch, acc, word, emo = SYL[z]
        steps.append(card(z, f"{parts_text(parts)}，拼起來是「{ch}」，{word}的{ch}",
                          f"{parts_tts(parts)}，拼起來是{ch}，{word}的{ch}", word=word, emoji=emo, sub=parts_text(parts)))
        steps.append(speak("換你拼拼看！", z, acc, ch, False))
    q = list(syls); random.shuffle(q)
    for z in q:
        parts = SYL[z][0]
        steps.append(pick("拼起來是哪一個？", z, others(syls, z), show=parts_text(parts), sound_tts=None))
    q = list(syls); random.shuffle(q)
    for z in q:
        steps.append(pick("仔細聽，是哪一個？", z, others(syls, z), sound_tts=SYL[z][1]))
    steps.append(say(outro))
    return {"id": lid, "title": title, "steps": steps}


lv = [
    spell_level("c4l1", "競技場大門", ["ㄅㄚ", "ㄇㄚ", "ㄉㄚ", "ㄊㄚ", "ㄏㄨ", "ㄍㄨ"],
                "我們來到義大利的羅馬競技場！大門要用拼音才打得開，把兩個符號連起來快快唸，就拼出一個字了。", "競技場大門打開了！"),
    spell_level("c4l2", "拱門長廊", ["ㄇㄠ", "ㄈㄟ", "ㄇㄚˇ", "ㄏㄨˇ", "ㄌㄨˋ", "ㄋㄧˇ"],
                "長長的拱門走廊裡，字還加上了聲調，記得聲調要唸對喔！", "拱門裡響起掌聲，你拼得又快又準！"),
    spell_level("c4l3", "競技場舞台", ["ㄏㄨㄚ", "ㄐㄧㄚ", "ㄒㄧㄚ", "ㄍㄨㄚ", "ㄧㄚ", "ㄒㄩㄝˇ"],
                "舞台中央有個寶箱，密碼是三個符號拼成的字，中間的ㄧ、ㄨ、ㄩ 要唸得輕快一點。", "寶箱打開了，裡面是一顆閃亮的星星，送給你！"),
]
chapters.append({"id": "c4", "title": "羅馬競技場", "short": "競技場", "emoji": "🏟️", "subtitle": "義大利・注音拼讀", "color": "#B5895A", "levels": lv})

# ───────────── 第 5 章：國字認讀 ─────────────
# 字, 注音, 同音字, 例詞, emoji
HZ = {
 "一": ("ㄧ", "一衣醫依伊1", "第一", "🥇"), "二": ("ㄦˋ", "二而兒耳2", "第二", "🥈"),
 "三": ("ㄙㄢ", "三散傘3", "三角形", "🔺"), "四": ("ㄙˋ", "四死絲思寺似4", "四葉草", "🍀"),
 "五": ("ㄨˇ", "五午舞屋無烏武5", "五根手指", "🖐️"), "六": ("ㄌㄧㄡˋ", "六流留劉溜柳6", "六隻腳", "🐜"),
 "人": ("ㄖㄣˊ", "人仁忍任認", "大人", "🧑"), "口": ("ㄎㄡˇ", "口扣寇", "門口", "🚪"),
 "手": ("ㄕㄡˇ", "手首守受收壽獸", "小手", "✋"), "目": ("ㄇㄨˋ", "目木母幕墓牧", "目光", "👀"),
 "耳": ("ㄦˇ", "耳二兒而爾", "耳朵", "👂"), "牙": ("ㄧㄚˊ", "牙鴨芽崖啞亞壓", "牙齒", "🦷"),
 "日": ("ㄖˋ", "日", "日出", "🌅"), "月": ("ㄩㄝˋ", "月越悅約岳樂", "月亮", "🌙"),
 "山": ("ㄕㄢ", "山衫刪閃杉", "高山", "⛰️"), "水": ("ㄕㄨㄟˇ", "水睡誰稅", "喝水", "💧"),
 "火": ("ㄏㄨㄛˇ", "火伙或貨活獲", "火山", "🌋"), "木": ("ㄇㄨˋ", "木目母幕牧墓", "木頭", "🪵"),
 "上": ("ㄕㄤˋ", "上尚商傷賞", "上樓", "⬆️"), "下": ("ㄒㄧㄚˋ", "下夏蝦嚇", "下雨", "🌧️"),
 "大": ("ㄉㄚˋ", "大打答達搭", "大象", "🐘"), "小": ("ㄒㄧㄠˇ", "小笑曉校效孝", "小鳥", "🐦"),
 "中": ("ㄓㄨㄥ", "中鐘終種重眾忠", "中午", "🕛"), "天": ("ㄊㄧㄢ", "天添田甜填", "天空", "☁️"),
 "十": ("ㄕˊ", "十時石實食拾", "十個", "🔟"), "八": ("ㄅㄚ", "八巴吧爸拔把8", "八爪章魚", "🐙"),
 "土": ("ㄊㄨˇ", "土吐兔圖突", "泥土", "🌱"), "工": ("ㄍㄨㄥ", "工公功攻弓宮", "工人", "👷"),
 "王": ("ㄨㄤˊ", "王往網忘望旺", "國王", "👑"),
}


def blank(word, ch):
    return word.replace(ch, "＿", 1)


def hanzi_level(lid, title, chars, intro, outro):
    steps = [say(intro)]
    for c in chars:
        z, acc, word, emo = HZ[c]
        steps.append(card(c, f"這個字是「{c}」，{word}的{c}", f"這個字是，{c}，{word}的{c}", word=word, emoji=emo, zhuyin=z))
        steps.append(speak("這個字怎麼唸？", c, acc, c, False, zhuyin=z))
    q = list(chars); random.shuffle(q)
    for c in q:
        steps.append(pick("仔細聽，是哪一個字？", c, others(chars, c), sound_tts=c))
    q = list(chars); random.shuffle(q)
    for c in q:
        z, acc, word, emo = HZ[c]
        steps.append(pick("空格裡要填哪一個字？", c, others(chars, c), prompt_tts=f"{word}，空格裡要填哪一個字？",
                          show=blank(word, c), emoji=emo))
    q = list(chars); random.shuffle(q)
    for c in q[:4]:
        z = HZ[c][0]
        steps.append(pick(f"注音「{z}」是哪一個字？", c, others(chars, c), prompt_tts="這個注音是哪一個字？", show=z))
    steps.append(say(outro))
    return {"id": lid, "title": title, "steps": steps}


lv = [
    hanzi_level("c5l1", "數字噴水池", list("一二三四五六"), "熱氣球飛到印度的泰姬瑪哈陵，白色的圓頂好壯觀！噴水池旁寫著數字，我們來認識它們。", "數字都認識了！"),
    hanzi_level("c5l2", "玫瑰花園", list("人口手目耳牙"), "花園裡藏著跟身體有關的字，摸摸自己的耳朵和手！", "身體的字你全會了！"),
    hanzi_level("c5l3", "水池的倒影", list("日月山水火木"), "長長的水池映著太陽、月亮和高山，大自然的字都在這裡。", "大自然的字好好記喔！"),
    hanzi_level("c5l4", "白色圓頂", list("上下大小中天"), "來到白色圓頂下面，學會這些字就能讀懂好多句子了！", "泰姬瑪哈陵全部完成，你好棒！"),
]
chapters.append({"id": "c5", "title": "泰姬瑪哈陵", "short": "泰姬陵", "emoji": "🕌", "subtitle": "印度・一二年級常用字", "color": "#8E7CC3", "levels": lv})

# ───────────── 第 6 章：寫字（筆順） ─────────────
# 座標 0~100，點的順序 = 書寫方向。依教育部標準字體筆順。
STROKES = {
 "一": [[(15, 50), (85, 50)]],
 "二": [[(25, 35), (75, 35)], [(12, 68), (88, 68)]],
 "三": [[(25, 22), (75, 22)], [(30, 50), (70, 50)], [(12, 80), (88, 80)]],
 "十": [[(12, 48), (88, 48)], [(50, 12), (50, 90)]],
 "人": [[(52, 12), (48, 45), (35, 70), (12, 90)], [(50, 42), (65, 68), (90, 90)]],
 "大": [[(12, 38), (88, 38)], [(50, 10), (48, 45), (35, 70), (12, 90)], [(52, 45), (68, 70), (90, 90)]],
 "天": [[(25, 22), (75, 22)], [(12, 45), (88, 45)], [(50, 22), (48, 52), (35, 74), (12, 90)], [(52, 52), (68, 74), (90, 90)]],
 "八": [[(40, 25), (32, 60), (12, 85)], [(60, 30), (72, 60), (90, 85)]],
 "上": [[(45, 15), (45, 80)], [(45, 48), (75, 48)], [(12, 82), (88, 82)]],
 "下": [[(12, 20), (88, 20)], [(45, 20), (45, 90)], [(52, 45), (68, 60)]],
 "口": [[(22, 22), (22, 80)], [(22, 22), (78, 22), (78, 80)], [(22, 78), (78, 78)]],
 "日": [[(28, 12), (28, 88)], [(28, 12), (72, 12), (72, 88)], [(28, 50), (72, 50)], [(28, 86), (72, 86)]],
 "中": [[(22, 30), (22, 68)], [(22, 30), (78, 30), (78, 68)], [(22, 66), (78, 66)], [(50, 8), (50, 94)]],
 "土": [[(25, 42), (75, 42)], [(50, 15), (50, 82)], [(12, 82), (88, 82)]],
 "工": [[(22, 20), (78, 20)], [(50, 20), (50, 80)], [(12, 80), (88, 80)]],
 "王": [[(20, 15), (80, 15)], [(25, 50), (75, 50)], [(50, 15), (50, 85)], [(12, 85), (88, 85)]],
 "山": [[(50, 12), (50, 82)], [(20, 40), (20, 82), (80, 82)], [(80, 40), (80, 82)]],
 "木": [[(12, 35), (88, 35)], [(50, 10), (50, 92)], [(48, 38), (30, 62), (12, 80)], [(52, 38), (70, 62), (88, 80)]],
 "小": [[(50, 10), (50, 85), (42, 80)], [(30, 40), (18, 65)], [(70, 40), (82, 62)]],
 "月": [[(28, 12), (28, 60), (15, 90)], [(28, 12), (75, 12), (75, 85), (65, 88)], [(28, 38), (75, 38)], [(28, 62), (75, 62)]],
}


def write_level(lid, title, chars, intro, outro):
    steps = [say(intro)]
    for c in chars:
        z, acc, word, emo = HZ[c]
        n = "一二三四五六七八"[len(STROKES[c]) - 1]
        steps.append(card(c, f"我們來寫「{c}」，{word}的{c}，一共{n}畫。", f"我們來寫，{c}，{word}的{c}，一共{n}畫。",
                          word=word, emoji=emo, zhuyin=z))
        steps.append({"t": "trace", "char": c, "strokes": [[list(p) for p in s] for s in STROKES[c]],
                      **line("照著筆順，用手指從圓點開始寫。")})
    steps.append(say(outro))
    return {"id": lid, "title": title, "steps": steps}


lv = [
    write_level("c6l1", "金字塔第一層", list("一二三十人"), "我們來到墨西哥的奇琴伊薩金字塔！每寫好一課就能往上爬一層。寫字要照著筆順，先上後下、先左後右。", "爬上第一層了，寫得好整齊！"),
    write_level("c6l2", "第二層石階", list("大天八上下"), "這一課有撇和捺，像溜滑梯一樣滑下來。", "撇捺寫得真漂亮，又往上爬了一層！"),
    write_level("c6l3", "第三層神殿", list("口日中土工"), "口字框要先寫左邊的豎，再寫上面轉彎的橫折。", "方方正正，寫得好棒！"),
    write_level("c6l4", "金字塔頂端", list("王山木小月"), "最後一課，寫完就能站上金字塔頂端了！", "恭喜你登上金字塔頂端，你是小小書法家！"),
]
chapters.append({"id": "c6", "title": "奇琴伊薩", "short": "金字塔", "emoji": "🌵", "subtitle": "墨西哥・跟著筆順寫國字", "color": "#C9A227", "levels": lv})

# ───────────── 第 7 章：測驗題庫（真實考卷） ─────────────
from exams import EXAMS


def pick2(prompt, answer, options, prompt_tts=None, show=None, emoji=None, hint=None):
    s = pick(prompt, answer, options, prompt_tts=prompt_tts, show=show, emoji=emoji)
    if hint:
        s["hint"] = sound(hint)
    return s


def shuffled(xs):
    xs = list(xs)
    random.shuffle(xs)
    return xs


def exam_levels(exam):
    levels = []
    for si, sec in enumerate(exam["sections"]):
        steps = [say(sec["intro"])]
        if "spell" in sec:
            items = sec["spell"]
            for it in items:
                show = " ＋ ".join(it["parts"])
                steps.append(pick2(f"{show} 拼起來是哪一個？", it["answer"], [it["answer"]] + it["wrong"],
                                   prompt_tts="先拼拼看，拼起來是哪一個？", show=show))
                others_w = [o["word"] for o in items if o is not it and it["answer"] not in o["word"].split()]
                steps.append(pick2(f"哪一個語詞裡有「{it['answer']}」？", it["word"], [it["word"]] + random.sample(others_w, 2),
                                   prompt_tts="哪一個語詞裡，有這個音？", show=it["answer"]))
        if "fill" in sec:
            for it in sec["fill"]:
                show = " ".join(x for x in (it["before"], "＿", it["after"]) if x)
                steps.append(pick2("看圖片，空格裡要填哪一個音？", it["answer"], [it["answer"]] + it["wrong"],
                                   show=show, emoji=it["emoji"], hint=it["tts"]))
        if "choose" in sec:
            for it in sec["choose"]:
                steps.append(pick2("讀一讀，選出正確的拼音。", it["answer"], [it["answer"]] + it["wrong"],
                                   show=it["sentence"], hint=it["tts"]))
        if "tone" in sec:
            for it in sec["tone"]:
                base = it["answer"].rstrip("ˊˇˋ")
                steps.append(pick2("［ ］裡的字是第幾聲？", it["answer"], tone_opts(base),
                                   prompt_tts="框框裡的字，是第幾聲？", show=it["sentence"], hint=it["tts"]))
        if "judge" in sec:
            for it in sec["judge"]:
                steps.append(pick2("意思對嗎？對的選 ⭕，錯的選 ❌。", "⭕" if it["answer"] else "❌", ["⭕", "❌"],
                                   prompt_tts="意思對嗎？對的選圈圈，錯的選叉叉。", show=it["sentence"], emoji=it["emoji"], hint=it["tts"]))
        if "read" in sec:
            r = sec["read"]
            steps.append({"t": "read", **line("先讀一讀這篇文章，讀完按下一步。"), "title": r["title"], "lines": r["lines"],
                          "passage": sound(r["tts"])})
            for q in r["questions"]:
                steps.append(pick2("選出正確的答案。", q["answer"], [q["answer"]] + q["wrong"],
                                   show=q["q"], hint=q["tts"]))
        steps.append(say(f"「{sec['title']}」完成了！"))
        levels.append({"id": f"{exam['id']}s{si+1}", "title": sec["title"], "steps": steps})
    return levels


lv = []
for ex in EXAMS:
    lv.extend(exam_levels(ex))
lv[0]["steps"].insert(0, say("最後一站是巴西的基督救世主像！要站上山頂，得先通過注音大考驗。"))
lv[-1]["steps"].append(say("恭喜你！我們和柴柴一起環遊了世界七大奇景，你是注音國字小達人！"))
chapters.append({"id": "c7", "title": "基督救世主像", "short": "救世主像", "emoji": "🌄", "subtitle": "巴西・注音大考驗（" + " / ".join(e["title"] for e in EXAMS) + "）",
                 "color": "#00897B", "levels": lv})

content = {"teacher": TEACHER, "common": common, "chapters": chapters}

out = os.path.join(ROOT, "app", "src", "main", "assets", "content.json")
with open(out, "w", encoding="utf-8") as f:
    json.dump(content, f, ensure_ascii=False, separators=(",", ":"))

# 檢查每個 tts 都有收錄
def walk(o):
    if isinstance(o, dict):
        if "tts" in o:
            assert key(o["tts"]) in voice_lines, o["tts"]
        if "sound" in o:
            assert key(o["sound"]) in voice_lines
        for v in o.values():
            walk(v)
    elif isinstance(o, list):
        for v in o:
            walk(v)
walk(content)

with open(os.path.join(HERE, "voice_lines.json"), "w", encoding="utf-8") as f:
    json.dump([{"key": k, "tts": v} for k, v in sorted(voice_lines.items())], f, ensure_ascii=False, indent=1)

nlv = sum(len(c["levels"]) for c in chapters)
nchars = sum(len(v) for v in voice_lines.values())
print(f"chapters={len(chapters)} levels={nlv} voice_lines={len(voice_lines)} chars={nchars}")
