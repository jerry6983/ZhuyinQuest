package com.xiaobenzhang.zhuyin

import android.app.Activity
import android.content.Context

/** 封測版用：六個年級全部免費，不含 Google 付款元件，也不需要網路權限。正式版用 src/paid 的那一份 */
@Suppress("UNUSED_PARAMETER")
class Shop(ctx: Context) {
    val pro = true
    val testUnlock = false
    val price: String? = null
    var message: String? = null

    fun restore(tell: Boolean) {}
    fun buy(activity: Activity) {}
    fun toggleTest() {}
}
