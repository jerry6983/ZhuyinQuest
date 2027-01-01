# 注音國字大冒險（com.xiaobenzhang.zhuyin）

- 原生 Android（Kotlin + Compose + 自己寫的 OpenGL 3D 地圖）和網頁版（`web/`）。全程用繁體中文。
- **封測開關**：`gradle.properties` 的 `betaFree`。`true` = 六個年級全部免費、不含付款元件（`app/src/free`）；`false` = 一年級免費、二到六年級 PRO（`app/src/paid`，商品 `zhuyinquest_lifetime`）。網頁版也看這個開關。
- **版本**：每次要上傳 Google Play，`app/build.gradle.kts` 的 `versionCode` 加一。目前 10（3.1-beta），還沒上傳過。
- **內容**：改題目後依序執行 `tools/build_content.py`、`make_zhuyin.py`、`make_font.py`、`build_web.py`。考卷挑戰（`tools/exams.py`）是自己出的題目，不要放真的考卷。
- **角色**：`tools/chars3d/`（鈴鈴老師、小主角，Blender）、`tools/shiba3d/`（柴柴）、`tools/icon/`（圖示）。
- **檢查**：推到 `store-shots` 分支會用模擬器打開 App 並截圖（結果在 `ui-shots-phone`、`ui-shots-tablet`）。推到 `main` 會產出測試用 APK 放在 Releases。
- **上架**：文字、圖片、隱私權政策、Play Console 答案都在 `store/`。這個專案是公開的，金鑰和密碼不能放進來。

## 上架進度（2027-01-01）
- [x] 封測版程式、圖示、商店圖文、隱私權政策、表單答案
- [x] 隱私權政策：https://qijia-app-a.vercel.app/zhuyinquest-privacy.html（檔案在 qijia-app-a 的 public/）
- [ ] 簽名的 AAB（金鑰由 Jerry 產生和保管）
- 商店名稱：「小本帳 注音國字大冒險：國小一到六年級」；手機桌面和 App 首頁維持「注音國字大冒險」
- 套件名稱：`com.xiaobenzhang.zhuyin`（2027-01-01 從舊名稱改過來）。Play Console 的舊草稿不用，用新名稱重新建立
- [x] Play Console 已用新套件名稱重新建立 App（App ID 4974212602072827146），表單和商店圖文全部儲存，還沒送審：內容分級 3+、目標年齡 6–12、錄音只短暫處理、不加 AI 標籤、不加入教師認可計畫、不顯示家庭政策徽章。另一個 App ID 4974392723627877739 是舊名稱的草稿，不要用
- [ ] 封閉測試（Alpha）的國家、測試人員由 Jerry 自己設定
- [ ] 上傳 AAB 到 Alpha、送審（送審前要先問 Jerry）
