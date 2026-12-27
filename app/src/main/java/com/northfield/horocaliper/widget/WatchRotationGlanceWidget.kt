package com.northfield.horocaliper.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.northfield.horocaliper.data.local.HoroDatabase
import com.northfield.horocaliper.data.local.UserPreferencesRepository
import com.northfield.horocaliper.domain.CaliperEngine
import com.northfield.horocaliper.domain.TimepieceAnalytics
import com.northfield.horocaliper.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class RotationWidgetSnapshot(
    val watchTitle: String,
    val caliberLine: String,
    val geometryLine: String,
    val driftLine: String,
)

class WatchRotationGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)
        provideContent {
            GlanceTheme {
                WidgetContent(snapshot)
            }
        }
    }

    private suspend fun loadSnapshot(context: Context): RotationWidgetSnapshot =
        withContext(Dispatchers.IO) {
            val prefs = UserPreferencesRepository(context).getSnapshot()
            val watches = HoroDatabase.getInstance(context).timepieceDao().getAllWithDriftsOnce()
            val active =
                watches.firstOrNull { it.timepiece.id == prefs.rotationWatchId }
                    ?: watches.firstOrNull { it.timepiece.isInRotation }
                    ?: watches.firstOrNull()

            if (active == null) {
                RotationWidgetSnapshot(
                    watchTitle = "No Active Rotation Watch",
                    caliberLine = "Open HoroCaliper Watch Box",
                    geometryLine = "Tap to measure lugs & add timepiece",
                    driftLine = "-- s/d",
                )
            } else {
                val w = active.timepiece
                val latestDrift = active.drifts.maxByOrNull { it.recordedAtEpochMs }?.driftSecondsPerDay
                val dia = CaliperEngine.formatMm(w.caseDiameterMm)
                val lug = CaliperEngine.formatMm(w.lugWidthMm)
                RotationWidgetSnapshot(
                    watchTitle = "${w.brand} ${w.model}".trim(),
                    caliberLine = "${w.caliber.ifBlank { "Mechanical" }} Ã‚Â· ${w.beatRateVph} vph",
                    geometryLine = "$dia mm case Ã‚Â· $lug mm lugs",
                    driftLine = TimepieceAnalytics.formatDrift(latestDrift),
                )
            }
        }

    @Composable
    private fun WidgetContent(snapshot: RotationWidgetSnapshot) {
        Column(
            modifier =
                GlanceModifier
                    .fillMaxSize()
                    .background(GlanceTheme.colors.surface)
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(12.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Horizontal.Start,
            ) {
                Text(
                    text = "ROTATION Ã‚Â· HOROCALIPER",
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = snapshot.watchTitle,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Text(
                text = snapshot.caliberLine,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp,
                ),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.height(6.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Text(
                    text = snapshot.geometryLine,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 12.sp,
                    ),
                    modifier = GlanceModifier.defaultWeight(),
                )
                Text(
                    text = snapshot.driftLine,
                    style = TextStyle(
                        color = GlanceTheme.colors.secondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            runCatching {
                val manager = GlanceAppWidgetManager(context)
                val ids = manager.getGlanceIds(WatchRotationGlanceWidget::class.java)
                ids.forEach { glanceId ->
                    WatchRotationGlanceWidget().update(context, glanceId)
                }
            }
        }
    }
}

class WatchRotationGlanceReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WatchRotationGlanceWidget()
}
