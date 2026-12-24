# 注音國字大冒險（網頁版）

純靜態網頁，沒有建置步驟。題目、配音和 App 用同一份：`app/src/main/assets/`。

- 改了題目、注音表或新增配音後，執行 `python3 tools/build_web.py`，會重新產生 `content.json`、`zy.json`、`voice.json`、`voice/`、`js/icons.js` 和字型
- `js/level.js` 是關卡，`js/app.js` 是首頁、清單、獎章、設定，`js/audio.js` 是配音和語音辨識
- 本機測試：在 `web/` 執行 `python -m http.server`，打開 http://localhost:8000
- 字型：justfont Open 粉圓（Huninn，SIL OFL 授權）
