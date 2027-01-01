package com.xiaobenzhang.zhuyin

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

/** 正式版用：PRO 版，Google Play 一次買斷（二到六年級）。封測版用 src/free 的那一份，由 gradle.properties 的 betaFree 決定 */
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
    val pro: Boolean get() = bought || testUnlock

    var price by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)

    private val client = BillingClient.newBuilder(ctx)
        .setListener { r, list -> main.post { onPurchases(r, list.orEmpty()) } }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    init {
        client.startConnection(object : BillingClientStateListener {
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
