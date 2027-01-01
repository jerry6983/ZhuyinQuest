# -*- coding: utf-8 -*-
"""
考卷挑戰：自己出的題目（一年級注音，題型和學校常見的評量一樣）。
只寫國字，注音由 zy.py（台灣讀音詞庫）標；句子裡避開「一」「不」，免得有變調的問題。

題型：
  spell   拼音造詞：(拆開的符號, 兩個錯的拼法, 語詞)
  fill    看圖填語詞：(圖, 語詞, 第幾個字挖空, 兩個錯的拼法)
  choose  選出正確的拼音：(句子, 第幾個字挖空, 錯的拼法)
  tone    第幾聲：(句子, 第幾個字)
  judge   看圖○×：(圖, 句子, 對不對)
  read    閱讀：標題、內文、問題 (問題, 正解, 兩個錯的)
"""
import zy


def zhu(text, blank=None, mark=None):
    """國字 → 一個字一個字的注音；blank = 挖空，mark = 用［ ］標出來、不寫聲調"""
    out = ""
    for i, (c, z) in enumerate(zip(text, zy.read(text))):
        if z is None: out = out.rstrip(" ") + c; continue
        z = zy.fix(z)
        out += ("＿" if i == blank else f"［{z.rstrip('ˊˇˋ')}］" if i == mark else z) + " "
    return out.strip()


def at(text, i): return zy.fix(zy.read(text)[i])
def spell(parts, wrong, word): return {"parts": parts, "answer": "".join(parts), "wrong": wrong, "word": zhu(word), "tts": word}
def fill(emoji, word, i, wrong): return {"emoji": emoji, "before": zhu(word[:i]) if i else "", "after": " ".join(zy.fix(z) for z in zy.read(word)[i + 1:]), "answer": at(word, i), "wrong": wrong, "tts": word}
def choose(s, i, wrong): return {"sentence": zhu(s, blank=i), "answer": at(s, i), "wrong": [wrong], "tts": s}
def tone(s, i): return {"sentence": zhu(s, mark=i), "answer": at(s, i), "tts": s}
def judge(emoji, s, ok): return {"emoji": emoji, "sentence": zhu(s), "answer": ok, "tts": s}
def ask(q, a, *wrong): return {"q": zhu(q), "tts": q, "answer": zhu(a), "wrong": [zhu(w) for w in wrong]}


STORY = ["滴答滴，下雨了。", "小青蛙，穿雨衣。", "小鴨子，踩水花。", "小蝸牛，躲進家。", "雨停了，太陽笑，", "天上掛著彩虹橋。"]

GRADE1 = {"id": "g1x", "title": "一年級注音挑戰", "sections": [
    {"title": "先拼音，再造詞", "intro": "先拼音，再選出有這個音的語詞。", "spell": [
        spell(["ㄇ", "ㄠ"], ["ㄇㄠˊ", "ㄅㄠ"], "小貓"), spell(["ㄌ", "ㄢˊ"], ["ㄋㄢˊ", "ㄌㄤˊ"], "藍色"), spell(["ㄕ", "ㄨˋ"], ["ㄙㄨˋ", "ㄔㄨˋ"], "大樹"),
        spell(["ㄏ", "ㄨ", "ㄚ"], ["ㄍㄨㄚ", "ㄏㄨㄛ"], "花朵"), spell(["ㄐ", "ㄧ", "ㄠˇ"], ["ㄑㄧㄠˇ", "ㄐㄧㄡˇ"], "腳丫"), spell(["ㄒ", "ㄩ", "ㄝˇ"], ["ㄒㄧㄝˇ", "ㄑㄩㄝˋ"], "雪人")]},
    {"title": "看圖填語詞", "intro": "第一大題：看圖片，空格裡要填哪一個音？", "fill": [
        fill("🐰", "兔子", 0, ["ㄉㄨˋ", "ㄊㄡˋ"]), fill("🍌", "香蕉", 1, ["ㄑㄧㄠ", "ㄐㄧㄡ"]), fill("🐧", "企鵝", 1, ["ㄦˊ", "ㄛˊ"]), fill("🍇", "葡萄", 1, ["ㄊㄡˊ", "ㄊㄠˋ"]),
        fill("🌙", "月亮", 1, ["ㄌㄧㄢˋ", "ㄋㄧㄤˋ"]), fill("🦒", "長頸鹿", 2, ["ㄌㄡˋ", "ㄖㄨˋ"]), fill("🍎", "蘋果", 1, ["ㄎㄨㄛˋ", "ㄍㄡˇ"]), fill("☂️", "雨傘", 1, ["ㄕㄢˇ", "ㄙㄤˇ"]), fill("🐝", "蜜蜂", 1, ["ㄏㄨㄥ", "ㄈㄤ"])]},
    {"title": "圈出正確的拼音", "intro": "第二大題：讀一讀句子，選出正確的拼音。", "choose": [
        choose("小鳥在樹上唱歌。", 5, "ㄔㄢˋ"), choose("弟弟喜歡喝牛奶。", 6, "ㄋㄟˇ"), choose("媽媽買了三顆西瓜。", 7, "ㄎㄨㄚ"), choose("小魚在池塘裡游來游去。", 4, "ㄊㄢˊ"),
        choose("青蛙跳進水裡。", 1, "ㄏㄨㄚ"), choose("我們去公園溜滑梯。", 4, "ㄩㄣˊ"), choose("老師教我們寫字。", 1, "ㄙ"), choose("妹妹的頭髮很長。", 6, "ㄔㄢˊ"),
        choose("奶奶種了紅色的花。", 4, "ㄏㄨㄣˊ"), choose("晚上可以看到星星。", 0, "ㄨㄤˇ"), choose("弟弟穿上新的襪子。", 6, "ㄏㄨㄚˋ"), choose("你喜歡吃草莓嗎？", 5, "ㄇㄞˊ")]},
    {"title": "寫出正確的聲調", "intro": "第三大題：方框裡的字是第幾聲？", "tone": [
        tone("今天早上吃了麵包。", 2), tone("今天早上吃了麵包。", 6), tone("兔子跑得很快。", 2), tone("兔子跑得很快。", 5), tone("爺爺帶我去看海。", 2), tone("爺爺帶我去看海。", 6),
        tone("草地上有紅蜻蜓。", 0), tone("草地上有紅蜻蜓。", 4), tone("妹妹的圍巾很漂亮。", 3)]},
    {"title": "看圖讀一讀", "intro": "第四大題：看圖讀一讀，意思對的選圈圈，錯的選叉叉。", "judge": [
        judge("👧📖", "妹妹在看書。", True), judge("🐱🐟", "小狗在吃魚。", False), judge("👦⚽", "哥哥在踢足球。", True), judge("🌧️☂️", "出太陽了，我們去游泳。", False), judge("👨🍳", "爸爸在煎蛋。", True), judge("🎂🕯️", "祝你生日快樂。", True)]},
    {"title": "讀一讀文章", "intro": "第五大題：讀一讀文章，再選出正確的答案。", "read": {
        "title": zhu("下雨了"), "lines": [zhu(l) for l in STORY], "tts": "下雨了。" + "".join(STORY),
        "questions": [ask("誰穿著雨衣？", "小青蛙", "小鴨子", "小蝸牛"), ask("小蝸牛躲進哪裡？", "家裡", "水裡", "樹上"), ask("雨停了，天上有什麼？", "彩虹", "月亮", "風箏")]}},
]}

EXAMS = [GRADE1]
