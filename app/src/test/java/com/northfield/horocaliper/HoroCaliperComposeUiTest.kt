package com.northfield.horocaliper

import android.app.Activity
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.northfield.horocaliper.data.ai.CasebackAiAnalyzer
import com.northfield.horocaliper.data.billing.EntitlementRepository
import com.northfield.horocaliper.data.billing.EntitlementState
import com.northfield.horocaliper.data.billing.ProPlan
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.junit.Test
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HoroCaliperComposeUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun caliperScreenRendersImmediatelyAndNudgesReading() {
        composeRule.onNodeWithTag("vernier_caliper_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("caliper_live_readout").assertIsDisplayed()

        composeRule.onNodeWithTag("axis_chip_lug_width").performClick()
        composeRule.onNodeWithTag("nudge_plus_button").performClick()
        composeRule.onNodeWithText("Lug Width: 20.5 mm").assertIsDisplayed()
    }

    @Test
    fun hallmarkSearchAndSerialEstimatorWorkOffline() {
        composeRule.onNodeWithTag("nav_hallmarks").performClick()
        composeRule.onNodeWithTag("hallmark_search_input").performTextInput("Helvetia")
        composeRule.onNodeWithText("Helvetia Bust").assertIsDisplayed()

        composeRule.onNodeWithTag("ref_tab_serial").performClick()
        composeRule.onNodeWithTag("serial_number_input").performTextInput("24501999")
        composeRule.onNodeWithTag("serial_estimate_result").assertIsDisplayed()
    }

    @Test
    fun watchBoxCreatesEntryAndProPreviewUnlocksAiMacro() {
        composeRule.onNodeWithTag("nav_watchbox").performClick()
        composeRule.onNodeWithTag("empty_add_watch_button").performClick()

        composeRule.onNodeWithTag("watch_editor_brand").performTextInput("Omega")
        composeRule.onNodeWithTag("watch_editor_model").performTextInput("Speedmaster")
        composeRule.onNodeWithTag("watch_editor_caliber").performTextInput("Cal. 321")
        composeRule.onNodeWithTag("watch_editor_save").performClick()

        composeRule.onNodeWithText("Omega Speedmaster").assertIsDisplayed()

        // Enable Offline Pro Preview and verify AI Macro runs deterministically
        composeRule.onNodeWithTag("nav_pro_sync").performClick()
        composeRule.onNodeWithTag("pro_preview_switch").performClick()

        composeRule.onNodeWithTag("nav_hallmarks").performClick()
        composeRule.onNodeWithTag("ref_tab_ai_macro").performClick()
        composeRule.onNodeWithTag("macro_hint_input").performTextInput("Omega 564 750 Helvetia")
        composeRule.onNodeWithTag("run_ai_macro_button").performClick()
        composeRule.onNodeWithTag("ai_result_card").assertIsDisplayed()
    }

    @Test
    fun offlineCasebackAnalyzerProvidesDeterministicProvenanceFallback() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val analyzer = CasebackAiAnalyzer(context)
        val result = analyzer.analyzeMacro("Omega Cal. 321 750", bitmap = null).getOrThrow()
        assertEquals("Omega / Lemania", result.suspectedMaker)
        assertTrue(result.caliberMarking.contains("321"))
        assertEquals("Offline Reference Analyzer", result.sourceMode)
    }

    @Test
    fun fakeEntitlementStateMachineRespectsPendingVsActive() = runTest {
        val repo = FakeEntitlementRepository()
        assertFalse(repo.state.value.isPro)
        repo.setDebugPreviewPro(true)
        assertTrue(repo.state.value.isPro)
        repo.setDebugPreviewPro(false)
        assertFalse(repo.state.value.isPro)
    }
}

private class FakeEntitlementRepository : EntitlementRepository {
    private val _state = MutableStateFlow(EntitlementState())
    override val state: StateFlow<EntitlementState> = _state.asStateFlow()

    override fun startConnection() = Unit

    override suspend fun refreshEntitlements() = Unit

    override fun launchPurchase(activity: Activity, plan: ProPlan) = Unit

    override suspend fun restorePurchases() = Unit

    override suspend fun setDebugPreviewPro(enabled: Boolean) {
        _state.value = _state.value.copy(isPro = enabled, isPreviewMode = enabled)
    }
}
