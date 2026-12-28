package com.detox.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews
import com.detox.app.MainActivity
import com.detox.app.R
import com.detox.app.di.DetoxWidgetEntryPoint
import com.detox.app.domain.session.AppState
import com.detox.app.domain.session.SessionSnapshot
import dagger.hilt.android.EntryPointAccessors

/**
 * Pushes the current [SessionSnapshot] into the home-screen widget.
 * The countdown itself is rendered by a system Chronometer, so it keeps
 * ticking without any app process being alive.
 */
object DetoxWidgetUpdater {

    fun updateAll(context: Context) {
        val coordinator = EntryPointAccessors
            .fromApplication(context.applicationContext, DetoxWidgetEntryPoint::class.java)
            .sessionCoordinator()
        update(context, coordinator.snapshot.value)
    }

    fun update(context: Context, snap: SessionSnapshot) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(
            ComponentName(context, DetoxWidgetProvider::class.java)
        )
        if (ids.isEmpty()) return
        val views = buildViews(context, snap)
        manager.updateAppWidget(ids, views)
    }

    private fun buildViews(context: Context, snap: SessionSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_detox)
        views.setChronometerCountDown(R.id.widget_timer, true)
        views.setOnClickPendingIntent(
            R.id.widget_title,
            PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
        when (snap.state) {
            AppState.ActiveSession -> {
                val session = snap.activeSession
                views.setTextViewText(R.id.widget_status, session?.packageName ?: "Сессия")
                if (session != null) {
                    val deadlineElapsed = session.startedAtElapsedMs + session.plannedDurationMs
                    views.setChronometer(R.id.widget_timer, deadlineElapsed, null, true)
                    views.setViewVisibility(R.id.widget_timer, android.view.View.VISIBLE)
                }
            }
            AppState.Cooldown -> {
                views.setTextViewText(R.id.widget_status, "Перерыв")
                val remaining = snap.cooldownEndsAtMs - System.currentTimeMillis()
                val base = SystemClock.elapsedRealtime() + remaining.coerceAtLeast(0)
                views.setChronometer(R.id.widget_timer, base, null, remaining > 0)
                views.setViewVisibility(R.id.widget_timer, if (remaining > 0) android.view.View.VISIBLE else android.view.View.GONE)
            }
            AppState.EquationChallenge, AppState.DurationSelection ->
                views.setTextViewText(R.id.widget_status, "Решите задачу")
            AppState.Intercepted ->
                views.setTextViewText(R.id.widget_status, "Контролируемое приложение")
            else -> views.setTextViewText(R.id.widget_status, "Всё чисто")
        }
        if (snap.state != AppState.ActiveSession && snap.state != AppState.Cooldown) {
            views.setViewVisibility(R.id.widget_timer, android.view.View.GONE)
        }
        return views
    }
}
