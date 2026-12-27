package com.northfield.horocaliper

import android.app.Application
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.northfield.horocaliper.data.ai.CasebackAiAnalyzer
import com.northfield.horocaliper.data.ai.CasebackAnalyzer
import com.northfield.horocaliper.data.billing.EntitlementRepository
import com.northfield.horocaliper.data.billing.PlayBillingEntitlementRepository
import com.northfield.horocaliper.data.cloud.CloudVaultSyncRepository
import com.northfield.horocaliper.data.local.HoroDatabase
import com.northfield.horocaliper.data.local.UserPreferencesRepository

class HoroCaliperApp : Application() {
    lateinit var database: HoroDatabase
        private set
    lateinit var preferencesRepository: UserPreferencesRepository
        private set
    lateinit var entitlementRepository: EntitlementRepository
        private set
    lateinit var casebackAnalyzer: CasebackAnalyzer
        private set
    lateinit var cloudSyncRepository: CloudVaultSyncRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = HoroDatabase.getInstance(this)
        preferencesRepository = UserPreferencesRepository(this)
        entitlementRepository = PlayBillingEntitlementRepository(this, preferencesRepository)
        casebackAnalyzer = CasebackAiAnalyzer(this)
        cloudSyncRepository =
            CloudVaultSyncRepository(
                context = this,
                timepieceDao = database.timepieceDao(),
                preferencesRepository = preferencesRepository,
            )
        publishDynamicShortcuts()
    }

    private fun publishDynamicShortcuts() {
        val measureLug =
            ShortcutInfoCompat.Builder(this, "dyn_measure_lug")
                .setShortLabel(getString(R.string.shortcut_measure_lug_short))
                .setLongLabel(getString(R.string.shortcut_measure_lug_long))
                .setIcon(IconCompat.createWithResource(this, R.drawable.ic_shortcut_caliper))
                .setIntent(
                    Intent(ACTION_MEASURE_LUG).apply {
                        setClass(this@HoroCaliperApp, MainActivity::class.java)
                    },
                )
                .build()

        val logDrift =
            ShortcutInfoCompat.Builder(this, "dyn_log_drift")
                .setShortLabel(getString(R.string.shortcut_log_drift_short))
                .setLongLabel(getString(R.string.shortcut_log_drift_long))
                .setIcon(IconCompat.createWithResource(this, R.drawable.ic_shortcut_drift))
                .setIntent(
                    Intent(ACTION_LOG_DRIFT).apply {
                        setClass(this@HoroCaliperApp, MainActivity::class.java)
                    },
                )
                .build()

        runCatching {
            ShortcutManagerCompat.setDynamicShortcuts(this, listOf(measureLug, logDrift))
        }
    }

    companion object {
        const val ACTION_MEASURE_LUG = "com.northfield.horocaliper.action.MEASURE_LUG"
        const val ACTION_LOG_DRIFT = "com.northfield.horocaliper.action.LOG_DRIFT"
    }
}
