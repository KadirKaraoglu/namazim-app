package com.kadir.namazim.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tasarımdaki çizgi simgeleri (docs/tasarim/html; 24×24, 1,8 çizgi). Simge kütüphanesi eklenmesin diye
 * birkaç simge burada çizilir; renk kullanıldığı yerde `tint` ile verilir.
 */
@Suppress("MagicNumber") // Simge yol koordinatları.
object NamazimIcons {
    val Back: ImageVector by lazy {
        lineIcon("back") {
            moveTo(19f, 12f)
            horizontalLineTo(5f)
            moveTo(11f, 6f)
            lineTo(5f, 12f)
            lineTo(11f, 18f)
        }
    }

    val Pin: ImageVector by lazy {
        lineIcon("pin") {
            moveTo(20f, 10f)
            curveTo(20f, 16f, 12f, 22f, 12f, 22f)
            curveTo(12f, 22f, 4f, 16f, 4f, 10f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 20f, y1 = 10f)
            close()
            moveTo(15f, 10f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 9f, y1 = 10f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 15f, y1 = 10f)
        }
    }

    val Check: ImageVector by lazy {
        lineIcon("check", width = 2.2f) {
            moveTo(20f, 6f)
            lineTo(9f, 17f)
            lineTo(4f, 12f)
        }
    }

    val Chevron: ImageVector by lazy {
        lineIcon("chevron") {
            moveTo(9f, 6f)
            lineTo(15f, 12f)
            lineTo(9f, 18f)
        }
    }

    val ChevronStart: ImageVector by lazy {
        lineIcon("chevronStart") {
            moveTo(15f, 6f)
            lineTo(9f, 12f)
            lineTo(15f, 18f)
        }
    }

    /** Ayarlar: sekiz dişli çark. */
    val Gear: ImageVector by lazy {
        lineIcon("gear") {
            val teeth = 8
            for (i in 0 until teeth * 2) {
                val angle = PI * i / teeth - PI / (teeth * 2)
                val r = if (i % 2 == 0) 9.5f else 7.5f
                val next = PI * (i + 1) / teeth - PI / (teeth * 2)
                val x1 = 12f + r * cos(angle).toFloat()
                val y1 = 12f + r * sin(angle).toFloat()
                if (i == 0) moveTo(x1, y1) else lineTo(x1, y1)
                lineTo(12f + r * cos(next).toFloat(), 12f + r * sin(next).toFloat())
            }
            close()
            moveTo(15f, 12f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 9f, y1 = 12f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 15f, y1 = 12f)
        }
    }

    /** Yaprak: vaktinde kılındı; destek simgesi. */
    val Leaf: ImageVector by lazy {
        lineIcon("leaf") {
            moveTo(5f, 19f)
            curveTo(5f, 10f, 10f, 5f, 19f, 5f)
            curveTo(19f, 14f, 14f, 19f, 5f, 19f)
            close()
            moveTo(5f, 19f)
            lineTo(13f, 11f)
        }
    }

    /** Su damlası: kaza. */
    val Drop: ImageVector by lazy {
        lineIcon("drop") {
            moveTo(12f, 3.5f)
            curveTo(12f, 3.5f, 6f, 10f, 6f, 14.5f)
            arcTo(6f, 6f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 18f, y1 = 14.5f)
            curveTo(18f, 10f, 12f, 3.5f, 12f, 3.5f)
            close()
        }
    }

    /** Fidan: seri. */
    val Sprout: ImageVector by lazy {
        lineIcon("sprout") {
            moveTo(12f, 20f)
            verticalLineTo(11f)
            moveTo(12f, 11f)
            curveTo(12f, 7f, 9f, 5f, 5f, 5f)
            curveTo(5f, 9f, 8f, 11f, 12f, 11f)
            moveTo(12f, 11f)
            curveTo(12f, 8f, 15f, 6f, 19f, 6f)
            curveTo(19f, 10f, 16f, 11f, 12f, 11f)
        }
    }

    /** Liste: "Listeden seç". */
    val List: ImageVector by lazy {
        lineIcon("list") {
            listOf(6f, 12f, 18f).forEach { y ->
                moveTo(8f, y)
                horizontalLineTo(21f)
                moveTo(3f, y)
                horizontalLineTo(3.01f)
            }
        }
    }

    /** Çalar saat: alarm izni. */
    val Alarm: ImageVector by lazy {
        lineIcon("alarm", width = 1.6f) {
            moveTo(20f, 13f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 4f, y1 = 13f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 20f, y1 = 13f)
            moveTo(12f, 9f)
            verticalLineTo(13f)
            lineTo(14.5f, 15.5f)
            moveTo(5f, 3f)
            lineTo(2f, 6f)
            moveTo(22f, 6f)
            lineTo(19f, 3f)
        }
    }

    /** Pil: pil ayarı. */
    val Battery: ImageVector by lazy {
        lineIcon("battery", width = 1.6f) {
            moveTo(4f, 7f)
            horizontalLineTo(17f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 19f, y1 = 9f)
            verticalLineTo(15f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 17f, y1 = 17f)
            horizontalLineTo(4f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 2f, y1 = 15f)
            verticalLineTo(9f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 4f, y1 = 7f)
            close()
            moveTo(22f, 11f)
            verticalLineTo(13f)
            moveTo(6f, 10f)
            verticalLineTo(14f)
            moveTo(9.5f, 10f)
            verticalLineTo(14f)
        }
    }

    /**
     * Lale: Özel hâl amblemi (G-144). Geçici çizgi simge; G-190'daki suluboya botanik çizim gelince yerini
     * alacak.
     */
    val Tulip: ImageVector by lazy {
        lineIcon("tulip") {
            // Çiçek: iki yan yaprak ve ortadaki taç.
            moveTo(8f, 4f)
            curveTo(6f, 7f, 6.5f, 11f, 12f, 12f)
            curveTo(17.5f, 11f, 18f, 7f, 16f, 4f)
            lineTo(14f, 6.5f)
            lineTo(12f, 3.5f)
            lineTo(10f, 6.5f)
            close()
            // Sap ve yapraklar.
            moveTo(12f, 12f)
            verticalLineTo(21f)
            moveTo(12f, 18f)
            curveTo(10f, 15f, 7f, 14.5f, 5.5f, 15f)
            moveTo(12f, 17f)
            curveTo(14f, 14.5f, 16.5f, 14f, 18.5f, 14.5f)
        }
    }

    private fun lineIcon(
        name: String,
        width: Float = 1.8f,
        block: PathBuilder.() -> Unit,
    ): ImageVector =
        ImageVector
            .Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = name in setOf("back", "chevron", "chevronStart"))
            .path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            ).build()
}
