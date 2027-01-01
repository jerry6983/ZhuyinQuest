package com.xiaobenzhang.zhuyin

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** 解鎖頁：先請大人算一題乘法，才會打開 Google Play 付款 */
@Composable
fun ProScreen(app: AppState, onBack: () -> Unit) {
    val shop = app.shop
    val activity = LocalContext.current as? Activity
    var gate by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().paper()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = d(20), vertical = d(16)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = d(460)).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(d(12))) {
                ShibaPic(ShibaMood.Happy, Modifier.padding(top = d(20)).size(d(160)))
                ZText(if (shop.pro) "PRO 版已解鎖" else "解鎖 PRO 版", size = s(30), color = W.Ink)
                ZText(if (shop.pro) "二到六年級都可以玩囉！" else "一次買斷，沒有月費", size = s(19), color = W.GreenDark)
                listOf("二到六年級，250 個關卡", "生字、語詞、成語、閱讀測驗", "沒有廣告").forEach { t ->
                    val shape = RoundedCornerShape(d(8), d(16), d(8), d(16))
                    Row(
                        Modifier.fillMaxWidth().clip(shape).background(W.Mint).border(1.5.dp, W.Line, shape).padding(d(14)),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(d(12)),
                    ) {
                        Box(Modifier.size(d(32)).clip(RoundedCornerShape(d(9))).background(W.Mint2), contentAlignment = Alignment.Center) { Icon24(R.drawable.ic_check, d(22)) }
                        FitZText(t, s(19), Modifier.weight(1f), color = W.Ink, center = false)
                    }
                }
                if (!shop.pro) {
                    NoteBtn("請爸爸媽媽解鎖" + (shop.price?.let { "  $it" } ?: ""), Modifier.fillMaxWidth(), primary = true, size = s(22)) { gate = true }
                    NoteBtn("恢復購買", Modifier.fillMaxWidth()) { shop.restore(true) }
                } else NoteBtn("去選關卡", Modifier.fillMaxWidth(), R.drawable.ic_next, primary = true, onClick = onBack)
                ZText("一年級 50 關永遠免費", size = s(16), color = W.OffText)
                if (BuildConfig.DEBUG) {
                    NoteBtn(if (shop.testUnlock) "測試版：關閉解鎖" else "測試版：先解鎖來測試", Modifier.fillMaxWidth(), size = s(17)) { shop.toggleTest() }
                    Text("這個按鈕只有測試版有，上架的正式版不會出現。", color = W.OffText, fontSize = s(13), style = BaseText)
                }
            }
        }
        Box(Modifier.padding(d(16))) { SquareBtn(R.drawable.ic_close, onClick = onBack) }

        if (gate) Overlay(onDismiss = { gate = false }) {
            val a = remember { (6..9).random() }
            val b = remember { (6..9).random() }
            val opts = remember { listOf(a * b, a * b + (1..4).random(), a * b - (2..6).random()).shuffled() }
            ZText("給爸爸媽媽", size = s(26))
            Text("請大人回答：$a × $b ＝ ？", fontSize = s(22), color = C.Ink, style = BaseText, textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(d(10))) {
                opts.forEach { n ->
                    NoteBtn("$n", Modifier.weight(1f)) {
                        gate = false
                        if (n == a * b && activity != null) shop.buy(activity) else if (n != a * b) shop.message = "答案不對，請大人來幫忙喔。"
                    }
                }
            }
        }
        shop.message?.let { m ->
            Overlay(onDismiss = { shop.message = null }) {
                ZText(m, size = s(21))
                NoteBtn("好了", Modifier.fillMaxWidth(), primary = true) { shop.message = null }
            }
        }
    }
}
