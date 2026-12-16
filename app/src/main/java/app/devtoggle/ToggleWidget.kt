package app.devtoggle

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews

/** 1x1 home-screen widget: shows the mode, tap to flip it. */
class ToggleWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        mgr.updateAppWidget(ids, views(ctx))
    }

    companion object {
        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx) ?: return
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, ToggleWidget::class.java))
            if (ids.isNotEmpty()) mgr.updateAppWidget(ids, views(ctx))
        }

        private fun views(ctx: Context): RemoteViews {
            val dev = DevMode.isDev(ctx)
            return RemoteViews(ctx.packageName, R.layout.widget).apply {
                setImageViewResource(R.id.widget_icon, if (dev) R.drawable.ic_code else R.drawable.ic_shield)
                setTextViewText(
                    R.id.widget_label,
                    ctx.getString(if (dev) R.string.mode_dev_short else R.string.mode_normal_short)
                )
                setInt(
                    R.id.widget_root, "setBackgroundResource",
                    if (dev) R.drawable.widget_bg_dev else R.drawable.widget_bg_normal
                )
                setOnClickPendingIntent(
                    R.id.widget_root,
                    ActionReceiver.pending(ctx, ActionReceiver.ACTION_TOGGLE)
                )
            }
        }
    }
}
