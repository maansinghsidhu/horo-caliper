package com.northfield.horocaliper.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.northfield.horocaliper.BuildConfig
import com.northfield.horocaliper.data.billing.EntitlementState
import com.northfield.horocaliper.data.billing.ProPlan
import com.northfield.horocaliper.data.cloud.CloudSyncState
import com.northfield.horocaliper.data.local.ThemeMode
import com.northfield.horocaliper.data.local.UserPreferences
import com.northfield.horocaliper.ui.state.HoroViewModel

@Composable
fun ProSyncScreen(
    entitlementState: EntitlementState,
    cloudSyncState: CloudSyncState,
    preferences: UserPreferences,
    viewModel: HoroViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? Activity

    val importBackupLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                viewModel.importJsonBackupFromUri(uri)
            }
        }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "HoroCaliper Pro & Cloud Vault",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        ProStatusBanner(entitlementState = entitlementState)

        ProUpgradePlansCard(
            entitlementState = entitlementState,
            onSelectPlan = { plan ->
                if (activity != null) {
                    viewModel.launchProPurchase(activity, plan)
                }
            },
            onRestore = viewModel::restorePurchases,
        )

        OfflinePreviewSwitchCard(
            isPreviewEnabled = preferences.proPreviewEnabled,
            onToggle = viewModel::setDebugPreviewPro,
        )

        CloudSyncCard(
            cloudSyncState = cloudSyncState,
            isPro = entitlementState.isPro,
            onSignIn = {
                if (activity != null) {
                    viewModel.signInWithGoogle(activity)
                }
            },
            onSyncNow = viewModel::syncCloudNow,
            onSignOut = viewModel::signOut,
        )

        BackupAndAppearanceCard(
            preferences = preferences,
            onExportJson = viewModel::exportJsonBackup,
            onImportJson = {
                importBackupLauncher.launch(arrayOf("application/json", "text/plain"))
            },
            onSelectTheme = viewModel::setThemeMode,
            onToggleDynamicColor = viewModel::setDynamicColor,
            onOpenPrivacy = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.PRIVACY_POLICY_URL))
                runCatching { context.startActivity(intent) }
            },
        )

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ProStatusBanner(entitlementState: EntitlementState) {
    Surface(
        color =
            if (entitlementState.isPro) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        shape = MaterialTheme.shapes.medium,
        modifier =
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Verified,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text =
                        when {
                            entitlementState.activePlanProductId != null -> "HoroCaliper Pro Active"
                            entitlementState.isPreviewMode -> "Pro Preview Mode Active (Offline Evaluation)"
                            entitlementState.isPendingPurchase -> "Payment Pending Confirmation"
                            else -> "Free Workshop Tier Active"
                        },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Text(
                text =
                    "Pro unlocks Gemini 2.5 Flash macro caseback/hallmark scans, encrypted multi-device " +
                        "Watch Box sync, insurance PDF dossiers, and caliber accuracy comparison.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            entitlementState.statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ProUpgradePlansCard(
    entitlementState: EntitlementState,
    onSelectPlan: (ProPlan) -> Unit,
    onRestore: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier =
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Upgrade to HoroCaliper Pro",
                style = MaterialTheme.typography.titleMedium,
            )
            entitlementState.offers.forEach { offer ->
                val isBestValue = offer.plan == ProPlan.YEARLY
                val title =
                    when (offer.plan) {
                        ProPlan.MONTHLY -> "Monthly Pass"
                        ProPlan.YEARLY -> "Annual Collector (Best Value)"
                        ProPlan.LIFETIME -> "Lifetime Master Unlock"
                    }
                val tag =
                    when (offer.plan) {
                        ProPlan.MONTHLY -> "plan_monthly_button"
                        ProPlan.YEARLY -> "plan_yearly_button"
                        ProPlan.LIFETIME -> "plan_lifetime_button"
                    }
                if (isBestValue) {
                    Button(
                        onClick = { onSelectPlan(offer.plan) },
                        modifier = Modifier.fillMaxWidth().testTag(tag),
                    ) {
                        Text("$title â€” ${offer.formattedPrice}")
                    }
                } else {
                    OutlinedButton(
                        onClick = { onSelectPlan(offer.plan) },
                        modifier = Modifier.fillMaxWidth().testTag(tag),
                    ) {
                        Text("$title â€” ${offer.formattedPrice}")
                    }
                }
            }
            TextButton(
                onClick = onRestore,
                modifier = Modifier.align(Alignment.End).testTag("restore_purchases_button"),
            ) {
                Text("Restore Purchases")
            }
        }
    }
}

@Composable
private fun OfflinePreviewSwitchCard(
    isPreviewEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = "Offline Pro Preview (Test Mode)",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Evaluate AI Macro, PDF Dossiers & Caliber Matrix offline before purchasing.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = isPreviewEnabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("pro_preview_switch"),
            )
        }
    }
}

@Composable
private fun CloudSyncCard(
    cloudSyncState: CloudSyncState,
    isPro: Boolean,
    onSignIn: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier =
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Optional Multi-Device Cloud Sync",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text =
                    if (cloudSyncState.signedInEmail != null) {
                        "Signed in: ${cloudSyncState.signedInEmail}"
                    } else {
                        "Offline-first by default. Sign in with Google only if you want multi-device sync."
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            cloudSyncState.statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (cloudSyncState.signedInUid == null) {
                    OutlinedButton(
                        onClick = onSignIn,
                        enabled = !cloudSyncState.isBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Sign in with Google")
                    }
                } else {
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Sign Out")
                    }
                }
                Button(
                    onClick = onSyncNow,
                    enabled = !cloudSyncState.isBusy && isPro,
                    modifier = Modifier.weight(1f).testTag("sync_now_button"),
                ) {
                    Icon(Icons.Outlined.CloudSync, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 2.dp))
                    Text("Sync Now")
                }
            }
        }
    }
}

@Composable
private fun BackupAndAppearanceCard(
    preferences: UserPreferences,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier =
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Local Backup & Instrument Display", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = onExportJson, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 2.dp))
                    Text("Export JSON")
                }
                OutlinedButton(onClick = onImportJson, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 2.dp))
                    Text("Import JSON")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = preferences.themeMode == mode,
                        onClick = { onSelectTheme(mode) },
                        label = { Text(mode.label) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Material You Dynamic Color", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = preferences.useDynamicColor, onCheckedChange = onToggleDynamicColor)
            }

            TextButton(onClick = onOpenPrivacy) {
                Icon(Icons.Outlined.OpenInNew, contentDescription = null)
                Spacer(Modifier.padding(horizontal = 3.dp))
                Text("Privacy Policy (${BuildConfig.VERSION_NAME})")
            }
        }
    }
}
