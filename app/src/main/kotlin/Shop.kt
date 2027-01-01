package com.jerry.zhuyinquest

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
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
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams

/** PRO 版：Google Play 一次買斷（二到六年級）。封測期間全部免費，見 gradle.properties 的 betaFree */
class Shop(ctx: Context) {
    companion object {
        /** Play 管理中心要建立同樣編號的「一次性產品」 */
        const val PRODUCT = "zhuyinquest_lifetime"
    }

    private val prefs = ctx.getSharedPreferences("shop", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private var product: ProductDetails? = null

    /** 買過了嗎（離線時用上次記住的結果） */
    var bought by mutableStateOf(prefs.getBoolean("pro", false))
        private set

    /** 測試版專用的開關，正式版沒有 */
    var testUnlock by mutableStateOf(BuildConfig.DEBUG && prefs.getBoolean("test", false))
        private set
    /** 封測版全部免費 */
    val pro: Boolean get() = BuildConfig.BETA_FREE || bought || testUnlock

    var price by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)

    private val client = BillingClient.newBuilder(ctx)
        .setListener { r, list -> main.post { onPurchases(r, list.orEmpty()) } }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    init {
        // 封測版不收費，不用連 Google Play 付款
        if (!BuildConfig.BETA_FREE) client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(r: BillingResult) {
                if (r.responseCode == BillingClient.BillingResponseCode.OK) { loadPrice(); restore(false) }
            }

            override fun onBillingServiceDisconnected() {}
        })
    }

    private fun loadPrice(then: (() -> Unit)? = null) {
        val q = QueryProductDetailsParams.newBuilder().setProductList(
            listOf(QueryProductDetailsParams.Product.newBuilder().setProductId(PRODUCT).setProductType(BillingClient.ProductType.INAPP).build()),
        ).build()
        client.queryProductDetailsAsync(q) { r, res ->
            main.post {
                product = if (r.responseCode == BillingClient.BillingResponseCode.OK) res.productDetailsList.firstOrNull() else null
                price = product?.oneTimePurchaseOfferDetails?.formattedPrice
                then?.invoke()
            }
        }
    }

    /** 恢復購買：換手機或重新安裝後，問 Google 有沒有買過 */
    fun restore(tell: Boolean) {
        val q = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        client.queryPurchasesAsync(q) { r, list ->
            main.post {
                if (r.responseCode != BillingClient.BillingResponseCode.OK) {
                    if (tell) message = "連不上 Google Play，請檢查網路後再試一次。"
                    return@post
                }
                val mine = list.filter { PRODUCT in it.products && it.purchaseState == Purchase.PurchaseState.PURCHASED }
                mine.forEach(::acknowledge)
                remember(mine.isNotEmpty())
                if (tell) message = if (bought) "已經恢復 PRO 版，謝謝你！" else "這個 Google 帳號沒有購買紀錄。"
            }
        }
    }

    fun buy(activity: Activity) {
        val p = product
        if (p == null) {
            loadPrice { if (product != null) buy(activity) else message = "現在連不上 Google Play 商店，請稍後再試。" }
            return
        }
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(p).build())).build()
        client.launchBillingFlow(activity, params)
    }

    private fun onPurchases(r: BillingResult, list: List<Purchase>) {
        when (r.responseCode) {
            BillingClient.BillingResponseCode.OK -> list.filter { PRODUCT in it.products }.forEach {
                if (it.purchaseState == Purchase.PurchaseState.PURCHASED) { acknowledge(it); remember(true); message = "解鎖成功！二到六年級都可以玩了。" }
                else message = "付款處理中，完成後會自動解鎖。"
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> restore(true)
            BillingClient.BillingResponseCode.USER_CANCELED -> {}
            else -> message = "購買沒有完成，請稍後再試。"
        }
    }

    /** 三天內要跟 Google 確認收到，不然會自動退款 */
    private fun acknowledge(p: Purchase) {
        if (p.isAcknowledged) return
        client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()) {}
    }

    private fun remember(on: Boolean) {
        bought = on
        prefs.edit().putBoolean("pro", on).apply()
    }

    fun toggleTest() {
        if (!BuildConfig.DEBUG) return
        testUnlock = !testUnlock
        prefs.edit().putBoolean("test", testUnlock).apply()
    }
}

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
