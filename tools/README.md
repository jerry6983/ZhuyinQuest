# 工具

- `build_content.py`：所有關卡、對話、筆順資料的來源。修改後執行 `python build_content.py`，
  會重新產生 `app/src/main/assets/content.json` 和 `voice_lines.json`。
- `make_voice.ps1`：用 Azure 台灣女聲（曉臻）把 `voice_lines.json` 裡的每一句話產生成 mp3，
  放到 `app/src/main/assets/voice/`。APP 會優先播放這些音檔，沒有的才用手機內建語音。
