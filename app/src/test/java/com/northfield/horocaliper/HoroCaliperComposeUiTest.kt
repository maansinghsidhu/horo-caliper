package com.northfield.horocaliper

import android.app.Activity
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ApplicationProvider
import com.northfield.horocaliper.data.ai.CasebackAiAnalyzer
import com.northfield.horocaliper.data.billing.EntitlementRepository
import com.northfield.horocaliper.data.billing.EntitlementState
import com.northfield.horocaliper.data.billing.ProPlan
import java.util.concurrent.TimeUnit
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
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
class HoroCaliperComposeUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun caliperScreenRendersImmediatelyAndNudgesReading() {
        composeRule.onNodeWithTag("vernier_caliper_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("caliper_live_readout").assertIsDisplayed()

        composeRule.onNodeWithTag("axis_chip_lug_width").performScrollTo().performClick()
        composeRule.onNodeWithTag("nudge_plus_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("caliper_live_readout").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Lug Width: 20.5 mm").assertIsDisplayed()
    }

    @Test
    fun hallmarkSearchAndSerialEstimatorWorkOffline() {
        composeRule.onNodeWithTag("nav_hallmarks").performClick()
        composeRule.onNodeWithTag("hallmark_search_input").performTextInput("Helvetia")
        composeRule.onNodeWithText("Helvetia Bust").assertIsDisplayed()

        composeRule.onNodeWithTag("ref_tab_serial").performScrollTo().performClick()
        composeRule.onNodeWithTag("serial_number_input").performTextInput("24501999")
        composeRule.onNodeWithTag("serial_estimate_result").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun watchBoxCreatesEntryAndProPreviewUnlocksAiMacro() {
        composeRule.onNodeWithTag("nav_watchbox").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("empty_add_watch_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("empty_add_watch_button").performClick()

        composeRule.onNodeWithTag("watch_editor_brand").performTextInput("Omega")
        composeRule.onNodeWithTag("watch_editor_model").performTextInput("Speedmaster")
        composeRule.onNodeWithTag("watch_editor_caliber").performTextInput("Cal. 321")
        composeRule.onNodeWithTag("watch_editor_save").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Omega Speedmaster").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Omega Speedmaster").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Saved Omega Speedmaster to Watch Box.").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.runOnIdle {
            ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
        }
        composeRule.mainClock.advanceTimeBy(5_000)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.runUiThreadTasks()
            composeRule.onAllNodesWithText("Saved Omega Speedmaster to Watch Box.").fetchSemanticsNodes().isEmpty()
        }

        // Enable Offline Pro Preview and verify AI Macro runs deterministically
        composeRule.onNodeWithTag("nav_pro_sync").performClick()
        composeRule.onNodeWithTag("sync_now_button").performScrollTo()
        composeRule.onNodeWithTag("pro_preview_switch").performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            ShadowLooper.runUiThreadTasks()
            composeRule.onAllNodesWithText("PRO").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithText("Pro Preview Mode Active (Offline Evaluation)")
                    .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("nav_hallmarks").performClick()
        composeRule.onNodeWithTag("ref_tab_ai_macro").performScrollTo().performClick()
        composeRule.onNodeWithTag("macro_hint_input").performScrollTo().performTextInput("Omega 564 750 Helvetia")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("run_ai_macro_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()
        try {
            composeRule.waitUntil(timeoutMillis = 8_000) {
                ShadowLooper.runUiThreadTasks()
                composeRule.onAllNodesWithTag("ai_result_card").fetchSemanticsNodes().isNotEmpty()
            }
        } catch (t: Throwable) {
            throw AssertionError(
                "ai_result_card missing after RunAiMacro. Semantics tree:\n" +
                    composeRule.onRoot(useUnmergedTree = true).printToString(),
                t,
            )
        }
        composeRule.onNodeWithTag("ai_result_card").performScrollTo().assertIsDisplayed()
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
