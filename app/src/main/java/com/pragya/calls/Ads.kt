package com.pragya.calls

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

object AdConfig {
    // Google's public TEST ad unit. Replace with your own AdMob native ad unit id before release.
    const val NATIVE_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"
}

private class AdViews(
    val icon: ImageView,
    val headline: TextView,
    val body: TextView,
    val cta: Button,
    val badge: TextView,
    val media: MediaView
)

private fun Context.dp(v: Int): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

private fun buildAdView(c: Context): NativeAdView {
    val root = NativeAdView(c)
    root.layoutParams = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    val col = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(c.dp(12), c.dp(10), c.dp(12), c.dp(12))
    }

    val top = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val icon = ImageView(c).apply {
        layoutParams = LinearLayout.LayoutParams(c.dp(40), c.dp(40))
        scaleType = ImageView.ScaleType.FIT_CENTER
    }
    val headline = TextView(c).apply {
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            leftMargin = c.dp(10)
            rightMargin = c.dp(8)
        }
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        typeface = Typeface.DEFAULT_BOLD
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    val badge = TextView(c).apply {
        text = "Ad"
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
        setPadding(c.dp(6), c.dp(1), c.dp(6), c.dp(1))
    }
    top.addView(icon)
    top.addView(headline)
    top.addView(badge)

    val body = TextView(c).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = c.dp(8) }
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }
    val media = MediaView(c).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, c.dp(140)
        ).apply { topMargin = c.dp(8) }
    }
    val cta = Button(c).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = c.dp(8) }
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
    }

    col.addView(top)
    col.addView(body)
    col.addView(media)
    col.addView(cta)
    root.addView(col)
    root.tag = AdViews(icon, headline, body, cta, badge, media)
    return root
}

private fun bindAd(root: NativeAdView, ad: NativeAd, bg: Int, fg: Int, accent: Int, onAccent: Int) {
    val c = root.context
    val h = root.tag as AdViews

    root.background = GradientDrawable().apply {
        cornerRadius = c.dp(16).toFloat()
        setColor(bg)
    }

    h.headline.text = ad.headline ?: ""
    h.headline.setTextColor(fg)

    h.body.text = ad.body ?: ""
    h.body.setTextColor(fg)
    h.body.visibility = if (ad.body.isNullOrBlank()) View.GONE else View.VISIBLE

    val iconDrawable = ad.icon?.drawable
    if (iconDrawable != null) {
        h.icon.setImageDrawable(iconDrawable)
        h.icon.visibility = View.VISIBLE
    } else {
        h.icon.visibility = View.GONE
    }

    val mc = ad.mediaContent
    if (mc != null) {
        h.media.mediaContent = mc
        h.media.visibility = View.VISIBLE
    } else {
        h.media.visibility = View.GONE
    }

    if (ad.callToAction.isNullOrBlank()) {
        h.cta.visibility = View.GONE
    } else {
        h.cta.text = ad.callToAction
        h.cta.setTextColor(onAccent)
        h.cta.backgroundTintList = ColorStateList.valueOf(accent)
        h.cta.visibility = View.VISIBLE
    }

    // Required "Ad" attribution badge
    h.badge.setTextColor(fg)
    h.badge.background = GradientDrawable().apply {
        cornerRadius = c.dp(4).toFloat()
        setStroke(c.dp(1), fg)
    }

    root.headlineView = h.headline
    root.bodyView = h.body
    root.iconView = h.icon
    root.mediaView = h.media
    root.callToActionView = h.cta
    root.setNativeAd(ad)
}

/**
 * One native ad card styled like the rest of the app.
 * Shows nothing at all (no empty gap) until an ad has loaded, or if loading fails.
 * Never use this inside the call screen.
 */
@Composable
fun NativeAdCard(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var ad by remember { mutableStateOf<NativeAd?>(null) }

    DisposableEffect(Unit) {
        var disposed = false
        val loader = AdLoader.Builder(ctx, AdConfig.NATIVE_UNIT_ID)
            .forNativeAd { loaded ->
                if (disposed) loaded.destroy() else {
                    ad?.destroy()
                    ad = loaded
                }
            }
            .withAdListener(object : AdListener() {})
            .build()
        loader.loadAd(AdRequest.Builder().build())
        onDispose {
            disposed = true
            ad?.destroy()
            ad = null
        }
    }

    val loaded = ad ?: return
    val s = MaterialTheme.colorScheme
    val bg = s.surfaceVariant.toArgb()
    val fg = s.onSurfaceVariant.toArgb()
    val accent = s.primary.toArgb()
    val onAccent = s.onPrimary.toArgb()

    AndroidView(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        factory = { c -> buildAdView(c) },
        update = { v -> bindAd(v, loaded, bg, fg, accent, onAccent) }
    )
}
