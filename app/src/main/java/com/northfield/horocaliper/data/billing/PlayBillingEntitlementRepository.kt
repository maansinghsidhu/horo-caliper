package com.northfield.horocaliper.data.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.northfield.horocaliper.data.local.UserPreferencesRepository
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Production Google Play Billing Library v8 (8.0.0) entitlement repository with
 * ON_RESUME reconciliation, pending-purchase safety, and offline preview support.
 */
class PlayBillingEntitlementRepository(
    context: Context,
    private val preferencesRepository: UserPreferencesRepository,
) : EntitlementRepository, PurchasesUpdatedListener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(EntitlementState())
    override val state: StateFlow<EntitlementState> = _state.asStateFlow()

    private val productDetailsById = mutableMapOf<String, ProductDetails>()

    private val billingClient: BillingClient =
        BillingClient.newBuilder(context.applicationContext)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .build(),
            )
            .enableAutoServiceReconnection()
            .setListener(this)
            .build()

    init {
        scope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                _state.update { current ->
                    val hasPlayPro = current.activePlanProductId != null
                    current.copy(
                        isPreviewMode = prefs.proPreviewEnabled,
                        isPro = hasPlayPro || prefs.proPreviewEnabled,
                    )
                }
            }
        }
    }

    override fun startConnection() {
        if (billingClient.isReady) {
            scope.launch {
                queryCatalog()
                refreshEntitlements()
            }
            return
        }
        billingClient.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    val connected = result.responseCode == BillingResponseCode.OK
                    _state.update {
                        it.copy(
                            isBillingConnected = connected,
                            statusMessage =
                                if (connected) null else "Play Billing offline (${result.debugMessage})",
                        )
                    }
                    if (connected) {
                        scope.launch {
                            queryCatalog()
                            refreshEntitlements()
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _state.update { it.copy(isBillingConnected = false) }
                }
            },
        )
    }

    override suspend fun refreshEntitlements() {
        if (!billingClient.isReady) return
        val subsPurchases = queryOwnedPurchases(ProductType.SUBS)
        val inAppPurchases = queryOwnedPurchases(ProductType.INAPP)
        handlePurchaseList(subsPurchases + inAppPurchases)
    }

    override fun launchPurchase(activity: Activity, plan: ProPlan) {
        if (!billingClient.isReady) {
            _state.update {
                it.copy(
                    statusMessage =
                        "Google Play Store unavailable on this device. Use Offline Pro Preview to inspect Pro tools.",
                )
            }
            startConnection()
            return
        }
        val details = productDetailsById[plan.productId]
        if (details == null) {
            _state.update {
                it.copy(
                    statusMessage =
                        "Product ${plan.productId} is not yet active in this Play track.",
                )
            }
            scope.launch { queryCatalog() }
            return
        }
        val productParamsBuilder =
            BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details)
        if (plan.isSubscription) {
            val offerToken =
                details.subscriptionOfferDetails
                    ?.firstOrNull()
                    ?.offerToken
            if (offerToken.isNullOrBlank()) {
                _state.update { it.copy(statusMessage = "No active subscription offer found.") }
                return
            }
            productParamsBuilder.setOfferToken(offerToken)
        }
        val flowParams =
            BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
                .build()
        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingResponseCode.OK) {
            _state.update { it.copy(statusMessage = "Checkout cancelled: ${result.debugMessage}") }
        }
    }

    override suspend fun restorePurchases() {
        if (!billingClient.isReady) {
            _state.update {
                it.copy(statusMessage = "Connect to Google Play to restore purchases.")
            }
            startConnection()
            return
        }
        refreshEntitlements()
        val current = _state.value
        if (current.activePlanProductId == null && !current.isPendingPurchase) {
            _state.update {
                it.copy(statusMessage = "No active HoroCaliper Pro purchases found on this Play account.")
            }
        }
    }

    override suspend fun setDebugPreviewPro(enabled: Boolean) {
        preferencesRepository.setProPreviewEnabled(enabled)
        _state.update { current ->
            current.copy(
                isPreviewMode = enabled,
                isPro = (current.activePlanProductId != null) || enabled,
                statusMessage =
                    if (enabled) {
                        "Offline Pro Preview enabled for evaluation."
                    } else {
                        "Returned to Free tier."
                    },
            )
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingResponseCode.OK -> {
                if (purchases != null) {
                    scope.launch { handlePurchaseList(purchases) }
                }
            }
            BillingResponseCode.USER_CANCELED -> {
                _state.update { it.copy(statusMessage = "Purchase cancelled.") }
            }
            else -> {
                _state.update { it.copy(statusMessage = "Play Billing error: ${result.debugMessage}") }
            }
        }
    }

    private suspend fun queryCatalog() {
        val subsList =
            ProPlan.entries.filter { it.isSubscription }.map {
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(it.productId)
                    .setProductType(ProductType.SUBS)
                    .build()
            }
        val inAppList =
            ProPlan.entries.filterNot { it.isSubscription }.map {
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(it.productId)
                    .setProductType(ProductType.INAPP)
                    .build()
            }
        queryProductGroup(subsList)
        queryProductGroup(inAppList)
        rebuildOffers()
    }

    private suspend fun queryProductGroup(products: List<QueryProductDetailsParams.Product>) {
        if (products.isEmpty()) return
        val params = QueryProductDetailsParams.newBuilder().setProductList(products).build()
        val fetched =
            suspendCancellableCoroutine<List<ProductDetails>> { cont ->
                billingClient.queryProductDetailsAsync(params) { billingResult, productDetailsResult ->
                    if (billingResult.responseCode == BillingResponseCode.OK) {
                        cont.resume(productDetailsResult.productDetailsList)
                    } else {
                        cont.resume(emptyList())
                    }
                }
            }
        fetched.forEach { productDetailsById[it.productId] = it }
    }

    private fun rebuildOffers() {
        val offers =
            ProPlan.entries.map { plan ->
                val details = productDetailsById[plan.productId]
                val price =
                    when {
                        details == null -> plan.fallbackPrice
                        plan.isSubscription ->
                            details.subscriptionOfferDetails
                                ?.firstOrNull()
                                ?.pricingPhases
                                ?.pricingPhaseList
                                ?.firstOrNull()
                                ?.formattedPrice
                                ?: plan.fallbackPrice
                        else ->
                            details.oneTimePurchaseOfferDetails?.formattedPrice ?: plan.fallbackPrice
                    }
                ProOfferDisplay(
                    plan = plan,
                    formattedPrice = price,
                    isPlayCatalogLoaded = details != null,
                )
            }
        _state.update { it.copy(offers = offers) }
    }

    private suspend fun queryOwnedPurchases(productType: String): List<Purchase> =
        suspendCancellableCoroutine { cont ->
            val params = QueryPurchasesParams.newBuilder().setProductType(productType).build()
            billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
                if (billingResult.responseCode == BillingResponseCode.OK) {
                    cont.resume(purchases)
                } else {
                    cont.resume(emptyList())
                }
            }
        }

    private suspend fun handlePurchaseList(purchases: List<Purchase>) {
        val knownIds = ProPlan.entries.map { it.productId }.toSet()
        val matching = purchases.filter { p -> p.products.any { it in knownIds } }

        val pending = matching.any { it.purchaseState == Purchase.PurchaseState.PENDING }
        val activePurchase = matching.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }

        if (activePurchase != null && !activePurchase.isAcknowledged) {
            acknowledgePurchase(activePurchase.purchaseToken)
        }

        val activeProductId = activePurchase?.products?.firstOrNull { it in knownIds }
        val previewOn = _state.value.isPreviewMode
        _state.update { current ->
            current.copy(
                activePlanProductId = activeProductId,
                isPendingPurchase = pending && activeProductId == null,
                isPro = (activeProductId != null) || previewOn,
                statusMessage =
                    when {
                        activeProductId != null -> "HoroCaliper Pro active ($activeProductId)"
                        pending -> "Payment pending confirmation Ã¢â‚¬â€ Pro unlocks once settled."
                        else -> current.statusMessage
                    },
            )
        }
    }

    private suspend fun acknowledgePurchase(purchaseToken: String) {
        suspendCancellableCoroutine { cont ->
            val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchaseToken).build()
            billingClient.acknowledgePurchase(params) {
                cont.resume(Unit)
            }
        }
    }
}
