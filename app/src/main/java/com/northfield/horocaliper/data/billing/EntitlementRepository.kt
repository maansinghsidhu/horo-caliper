package com.northfield.horocaliper.data.billing

import android.app.Activity
import kotlinx.coroutines.flow.StateFlow

enum class ProPlan(
    val productId: String,
    val fallbackPrice: String,
    val isSubscription: Boolean,
) {
    MONTHLY("horocaliper_pro_monthly", "$4.99 / mo", true),
    YEARLY("horocaliper_pro_yearly", "$29.99 / yr", true),
    LIFETIME("horocaliper_pro_lifetime", "$59.99 once", false),
}

data class ProOfferDisplay(
    val plan: ProPlan,
    val formattedPrice: String,
    val isPlayCatalogLoaded: Boolean,
)

data class EntitlementState(
    val isPro: Boolean = false,
    val activePlanProductId: String? = null,
    val isPreviewMode: Boolean = false,
    val isBillingConnected: Boolean = false,
    val isPendingPurchase: Boolean = false,
    val statusMessage: String? = null,
    val offers: List<ProOfferDisplay> =
        ProPlan.entries.map { ProOfferDisplay(it, it.fallbackPrice, isPlayCatalogLoaded = false) },
)

interface EntitlementRepository {
    val state: StateFlow<EntitlementState>

    fun startConnection()

    suspend fun refreshEntitlements()

    fun launchPurchase(activity: Activity, plan: ProPlan)

    suspend fun restorePurchases()

    suspend fun setDebugPreviewPro(enabled: Boolean)
}
