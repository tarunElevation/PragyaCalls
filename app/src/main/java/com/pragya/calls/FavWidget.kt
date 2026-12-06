package com.pragya.calls

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.view.View
import android.widget.RemoteViews

class FavWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        val favs = ArrayList<Pair<String, String>>()
        try {
            ctx.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                "starred=1", null, "display_name ASC"
            )?.use { c ->
                while (c.moveToNext() && favs.size < 4) {
                    val n = c.getString(0) ?: continue
                    if (favs.none { it.first == n }) favs.add(Pair(n, c.getString(1) ?: ""))
                }
            }
        } catch (e: Exception) { }
        val rv = RemoteViews(ctx.packageName, R.layout.widget_fav)
        val vs = intArrayOf(R.id.fav1, R.id.fav2, R.id.fav3, R.id.fav4)
        for (i in 0..3) {
            if (i < favs.size) {
                rv.setTextViewText(vs[i], "\uD83D\uDCDE  " + favs[i].first)
                rv.setViewVisibility(vs[i], View.VISIBLE)
                val it = Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(favs[i].second))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                rv.setOnClickPendingIntent(vs[i], PendingIntent.getActivity(ctx, i, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            } else if (i == 0) {
                rv.setTextViewText(vs[i], "Pick a ★ favorite in Contacts")
                rv.setViewVisibility(vs[i], View.VISIBLE)
            } else rv.setViewVisibility(vs[i], View.GONE)
        }
        mgr.updateAppWidget(ids, rv)
    }
}
