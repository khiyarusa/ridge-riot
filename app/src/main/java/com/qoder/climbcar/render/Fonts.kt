package com.qoder.climbcar.render

import android.content.Context
import android.graphics.Typeface

/**
 * Bundled Vazirmatn faces.  Android's default Arabic fallback is a bookish Naskh
 * face; Vazirmatn is a modern UI typeface with matching Latin glyphs, which keeps
 * Persian labels, Latin units and numbers visually consistent on every OEM ROM.
 *
 * Loading is deliberately defensive: if an OEM rejects the asset, the renderers
 * fall back to the platform sans-serif family instead of crashing.
 */
object Fonts {

    var body: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        private set
    var medium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        private set
    var bold: Typeface = Typeface.create("sans-serif", Typeface.BOLD)
        private set
    var black: Typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        private set

    fun load(context: Context) {
        body = asset(context, "fonts/Vazirmatn-Regular.ttf", body)
        medium = asset(context, "fonts/Vazirmatn-Medium.ttf", medium)
        bold = asset(context, "fonts/Vazirmatn-Bold.ttf", bold)
        black = asset(context, "fonts/Vazirmatn-Black.ttf", black)
    }

    private fun asset(context: Context, path: String, fallback: Typeface): Typeface =
        try {
            Typeface.createFromAsset(context.assets, path)
        } catch (ignored: Throwable) {
            fallback
        }
}
