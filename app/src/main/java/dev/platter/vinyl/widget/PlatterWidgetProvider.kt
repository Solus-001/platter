package dev.platter.vinyl.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import dev.platter.vinyl.MainActivity
import dev.platter.vinyl.player.PlatterPlaybackService

/**
 * Android 11–16 home screen pixel-art vinyl turntable widget receiver.
 *
 * Forwards Prev / Play-Pause / Next broadcasts directly to [PlatterPlaybackService] when a
 * playback session is active, or launches [MainActivity] when no queue is loaded yet.
 */
class PlatterWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == ACTION_PLAY_PAUSE || action == ACTION_NEXT || action == ACTION_PREV) {
            val handled = PlatterPlaybackService.dispatchWidgetAction(context, action)
            if (!handled) {
                val launch = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                context.startActivity(launch)
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        PlatterWidgetUpdater.updateAllWidgets(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        PlatterWidgetUpdater.updateAllWidgets(context)
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "dev.platter.vinyl.widget.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "dev.platter.vinyl.widget.ACTION_NEXT"
        const val ACTION_PREV = "dev.platter.vinyl.widget.ACTION_PREV"
    }
}
