package frqme.isa.m3l

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable

/**
 * Builds a wallpaper-themed version of an Android adaptive icon.
 *
 * Apps that ship a monochrome layer use it directly. Apps that only have a
 * foreground layer get a silhouette of that layer tinted with the active
 * theme color. Non-adaptive icons are left alone, matching how Android's own
 * themed-icon feature behaves.
 */
internal fun Drawable.asThemedIcon(
    backgroundArgb: Int,
    foregroundArgb: Int,
): Drawable {
    val adaptive = mutate() as? AdaptiveIconDrawable ?: return this

    adaptive.monochrome?.mutate()?.let { mono ->
        mono.setTint(foregroundArgb)
        return AdaptiveIconDrawable(ColorDrawable(backgroundArgb), mono)
    }

    val foreground = adaptive.foreground?.mutate() ?: return this
    return AdaptiveIconDrawable(
        ColorDrawable(backgroundArgb),
        BitmapDrawable(tintToBitmap(foreground, foregroundArgb)),
    )
}

private fun tintToBitmap(drawable: Drawable, color: Int): Bitmap {
    val size = 108
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.bounds = Rect(0, 0, size, size)
    drawable.draw(canvas)

    canvas.drawRect(
        0f,
        0f,
        size.toFloat(),
        size.toFloat(),
        Paint().apply {
            this.color = color
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        },
    )
    return bitmap
}
