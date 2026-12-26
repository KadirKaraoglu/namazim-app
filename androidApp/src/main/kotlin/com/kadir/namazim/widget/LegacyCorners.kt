package com.kadir.namazim.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.core.graphics.createBitmap
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Android 12 öncesi için: [resId] görselini widget'ın en-boy oranında ortadan kırpar ve köşelerini [corner]
 * kadar yuvarlar. Glance bu sürümlerde kırpma yapamadığından köşe görselin kendisine işlenir.
 */
internal fun roundedCrop(
    context: Context,
    resId: Int,
    size: DpSize,
    corner: Dp,
): Bitmap {
    val source = BitmapFactory.decodeResource(context.resources, resId)
    val aspect = if (size.height.value > 0f) size.width.value / size.height.value else 1f
    // Çıktı kaynağın çözünürlüğünü aşmaz; uzun kenar kaynağın kenarı kadar.
    val outW: Int
    val outH: Int
    if (aspect >= 1f) {
        outW = source.width
        outH = (source.width / aspect).roundToInt().coerceAtLeast(1)
    } else {
        outH = source.height
        outW = (source.height * aspect).roundToInt().coerceAtLeast(1)
    }
    val scale = max(outW.toFloat() / source.width, outH.toFloat() / source.height)
    val matrix =
        Matrix().apply {
            setScale(scale, scale)
            postTranslate((outW - source.width * scale) / 2f, (outH - source.height * scale) / 2f)
        }
    val shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
    // Köşe yarıçapı dp'den, çıktının widget'a göre ölçeğiyle piksele çevrilir.
    val pxPerDp = if (size.width.value > 0f) outW / size.width.value else 1f
    val radius = corner.value * pxPerDp
    return createBitmap(outW, outH).also { out ->
        android.graphics.Canvas(out).drawRoundRect(RectF(0f, 0f, outW.toFloat(), outH.toFloat()), radius, radius, paint)
    }
}
