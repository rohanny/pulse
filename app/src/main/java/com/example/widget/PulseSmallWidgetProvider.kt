package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.R
import com.example.data.PulseDatabase
import com.example.model.DrinkType
import com.example.model.WaterLog
import com.example.model.todayDateKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class PulseSmallWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_SMALL_WIDGET_TAP) {
            val prefs = context.getSharedPreferences("pulse_widget_prefs", Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val lastTap = prefs.getLong("last_small_tap_ms", 0L)
            val isDoubleTap = (now - lastTap) in 1L..350L

            if (isDoubleTap) {
                prefs.edit().putLong("last_small_tap_ms", 0L).apply()
                pendingTapJob?.cancel()
                pendingTapJob = null
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val dao = PulseDatabase.getDatabase(context).hydrationDao()
                        val todayKey = todayDateKey()
                        val latest = dao.observeAllLogs().firstOrNull().orEmpty()
                            .filter { it.dateKey == todayKey }
                            .maxByOrNull { it.id }
                        if (latest != null) {
                            dao.deleteWaterLogById(latest.id)
                        }
                        refresh(context)
                    } finally {
                        pendingResult.finish()
                    }
                }
            } else {
                prefs.edit().putLong("last_small_tap_ms", now).apply()
                pendingTapJob?.cancel()
                val pendingResult = goAsync()
                pendingTapJob = CoroutineScope(Dispatchers.IO).launch {
                    try {
                        delay(360L)
                        val dao = PulseDatabase.getDatabase(context).hydrationDao()
                        val settings = dao.observeSettings().firstOrNull()
                        val cupMl = settings?.defaultCupMl ?: 150L
                        dao.insertWaterLog(
                            WaterLog(
                                amountMl = cupMl,
                                dateKey = todayDateKey(),
                                drinkType = DrinkType.WATER.name
                            )
                        )
                        refresh(context)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        private var pendingTapJob: Job? = null
        private const val ACTION_SMALL_WIDGET_TAP = "com.example.action.SMALL_WIDGET_TAP"

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PulseSmallWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                updateAll(context, manager, ids)
            }
        }

        private fun updateAll(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            CoroutineScope(Dispatchers.IO).launch {
                val dao = PulseDatabase.getDatabase(context).hydrationDao()
                val settings = dao.observeSettings().firstOrNull()
                val goalMl = settings?.dailyGoalMl ?: 2500L
                val todayKey = todayDateKey()
                val totalMl = dao.observeAllLogs().firstOrNull().orEmpty()
                    .filter { it.dateKey == todayKey }.sumOf { it.amountMl }
                val percent = if (goalMl > 0L) ((totalMl * 100L) / goalMl).coerceIn(0L, 100L) else 0L

                val tapIntent = Intent(context, PulseSmallWidgetProvider::class.java).apply {
                    action = ACTION_SMALL_WIDGET_TAP
                }
                val tapPendingIntent = PendingIntent.getBroadcast(
                    context,
                    10,
                    tapIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val showBg = context.getSharedPreferences("pulse_theme_prefs", Context.MODE_PRIVATE)
                    .getBoolean("widget_bg", true)
                appWidgetIds.forEach { id ->
                    val views = RemoteViews(context.packageName, R.layout.widget_pulse_small).apply {
                        setInt(
                            R.id.widget_root,
                            "setBackgroundResource",
                            if (showBg) R.drawable.widget_pulse_background else android.R.color.transparent
                        )
                        setProgressBar(R.id.widget_progress, 100, percent.toInt(), false)
                        setTextViewText(R.id.widget_percent, "$percent%")
                        setOnClickPendingIntent(R.id.widget_root, tapPendingIntent)
                    }
                    appWidgetManager.updateAppWidget(id, views)
                }
            }
        }
    }
}
