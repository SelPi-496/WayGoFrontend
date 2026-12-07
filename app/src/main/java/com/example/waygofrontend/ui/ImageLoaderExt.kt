package com.example.waygofrontend.ui

import android.widget.ImageView
import androidx.annotation.DrawableRes
import coil.load
import com.example.waygofrontend.data.remote.RetrofitClient

fun ImageView.loadWaygoPhoto(imageUrl: String?, @DrawableRes fallbackRes: Int) {
    val resolved = RetrofitClient.resolveImageUrl(imageUrl)
    setBackgroundResource(fallbackRes)
    if (resolved == null) {
        setImageDrawable(null)
        return
    }
    load(resolved) {
        crossfade(200)
        placeholder(fallbackRes)
        error(fallbackRes)
        fallback(fallbackRes)
    }
}
