package com.qoder.climbcar.render

import android.content.Context
import android.graphics.Typeface

/**
 * Bundled Vazirmatn faces, subset to Persian + Latin UI glyphs.
 * Only two weights ship (Regular and Bold) to keep the font budget under 260 KB;
 * [medium] and [black] map onto those two faces so renderers keep a stable API.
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
        medium = body
        bold = asset(context, "fonts/Vazirmatn-Bold.ttf", bold)
        black = bold
    }

    private fun asset(context: Context, path: String, fallback: Typeface): Typeface =
        try {
            Typeface.createFromAsset(context.assets, path)
        } catch (ignored: Throwable) {
            fallback
        }
}
