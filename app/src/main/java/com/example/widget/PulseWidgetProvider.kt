package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.PulseDatabase
import com.example.model.DrinkType
import com.example.model.WaterLog
import com.example.model.todayDateKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class PulseWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_WIDGET_QUICK_LOG) {
            val prefs = context.getSharedPreferences("pulse_widget_prefs", Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val lastTap = prefs.getLong("last_tap_ms", 0L)
            val isDoubleTap = (now - lastTap) in 1L..350L

            if (isDoubleTap) {
                prefs.edit().putLong("last_tap_ms", 0L).apply()
                pendingSingleTapJob?.cancel()
                pendingSingleTapJob = null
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
                prefs.edit().putLong("last_tap_ms", now).apply()
                pendingSingleTapJob?.cancel()
                val pendingResult = goAsync()
                pendingSingleTapJob = CoroutineScope(Dispatchers.IO).launch {
                    try {
                        kotlinx.coroutines.delay(360L)
                        val dao = PulseDatabase.getDatabase(context).hydrationDao()
                        val settings = dao.observeSettings().firstOrNull()
                        val goalMl = settings?.dailyGoalMl ?: 2500L
                        val defaultCup = settings?.defaultCupMl ?: 150L
                        val cupMl = intent.getLongExtra(EXTRA_AMOUNT_ML, defaultCup)
                        val todayKey = todayDateKey()
                        val beforeMl = dao.observeAllLogs().firstOrNull().orEmpty()
                            .filter { it.dateKey == todayKey }.sumOf { it.amountMl }
                        val oldPct = if (goalMl > 0L) ((beforeMl * 100L) / goalMl).coerceIn(0L, 100L).toInt() else 0

                        dao.insertWaterLog(
                            WaterLog(
                                amountMl = cupMl,
                                dateKey = todayKey,
                                drinkType = DrinkType.WATER.name
                            )
                        )
                        val afterMl = beforeMl + cupMl
                        val newPct = if (goalMl > 0L) ((afterMl * 100L) / goalMl).coerceIn(0L, 100L).toInt() else 0

                        val manager = AppWidgetManager.getInstance(context)
                        val ids = manager.getAppWidgetIds(ComponentName(context, PulseWidgetProvider::class.java))
                        if (ids.isNotEmpty() && newPct > oldPct) {
                            val steps = 6
                            for (s in 1 until steps) {
                                val interp = oldPct + ((newPct - oldPct) * s) / steps
                                ids.forEach { id ->
                                    val views = RemoteViews(context.packageName, R.layout.widget_pulse_dark).apply {
                                        setProgressBar(R.id.widget_progress, 100, interp, false)
                                        setTextViewText(R.id.widget_percent, "$interp%")
                                    }
                                    manager.partiallyUpdateAppWidget(id, views)
                                }
                                kotlinx.coroutines.delay(35L)
                            }
                        }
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
        updateAllWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        private var pendingSingleTapJob: kotlinx.coroutines.Job? = null
        private const val ACTION_WIDGET_QUICK_LOG = "com.example.action.WIDGET_QUICK_LOG"
        private const val EXTRA_AMOUNT_ML = "extra_amount_ml"
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PulseWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                updateAllWidgets(context, manager, ids)
            }
        }

        private fun updateAllWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            CoroutineScope(Dispatchers.IO).launch {
                val dao = PulseDatabase.getDatabase(context).hydrationDao()
                val settings = dao.observeSettings().firstOrNull()
                val goalMl = settings?.dailyGoalMl ?: 2500L
                val cupMl = settings?.defaultCupMl ?: 250L
                val todayKey = todayDateKey()
                val logs = dao.observeAllLogs().firstOrNull().orEmpty()
                val totalMl = logs.filter { it.dateKey == todayKey }.sumOf { it.amountMl }
                val percent = if (goalMl > 0L) ((totalMl * 100L) / goalMl).coerceIn(0L, 100L) else 0L

                val launchIntent = Intent(context, MainActivity::class.java)
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val quickLogIntent = Intent(context, PulseWidgetProvider::class.java).apply {
                    action = ACTION_WIDGET_QUICK_LOG
                    putExtra(EXTRA_AMOUNT_ML, cupMl)
                }
                val quickLogPendingIntent = PendingIntent.getBroadcast(
                    context,
                    1,
                    quickLogIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val quick250Intent = Intent(context, PulseWidgetProvider::class.java).apply {
                    action = ACTION_WIDGET_QUICK_LOG
                    putExtra(EXTRA_AMOUNT_ML, 250L)
                }
                val quick250PendingIntent = PendingIntent.getBroadcast(
                    context,
                    2,
                    quick250Intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val quick500Intent = Intent(context, PulseWidgetProvider::class.java).apply {
                    action = ACTION_WIDGET_QUICK_LOG
                    putExtra(EXTRA_AMOUNT_ML, 500L)
                }
                val quick500PendingIntent = PendingIntent.getBroadcast(
                    context,
                    3,
                    quick500Intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val showBg = context.getSharedPreferences("pulse_theme_prefs", Context.MODE_PRIVATE)
                    .getBoolean("widget_bg", true)
                appWidgetIds.forEach { appWidgetId ->
                    val views = RemoteViews(context.packageName, R.layout.widget_pulse_dark).apply {
                        setInt(
                            R.id.widget_root,
                            "setBackgroundResource",
                            if (showBg) R.drawable.widget_pulse_background else android.R.color.transparent
                        )
                        setTextViewText(R.id.widget_percent, "$percent%")
                        setTextViewText(R.id.widget_intake, "$totalMl / $goalMl ml")
                        setProgressBar(R.id.widget_progress, 100, percent.toInt(), false)
                        setOnClickPendingIntent(R.id.widget_root, quickLogPendingIntent)
                    }
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            }
        }
    }
}
