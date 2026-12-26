package com.kadir.namazim.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import namazim.sharedui.generated.resources.Res
import namazim.sharedui.generated.resources.lora
import org.jetbrains.compose.resources.Font

/**
 * Uygulamanın tek renk kaynağı. Material'in varsayılan mor şeması ve kırmızı hata rengi
 * kullanılmaz; hata rengi de sıcak bir kahve tonudur (kırmızı yok kuralı).
 */
private val NamazimColorScheme =
    lightColorScheme(
        primary = NamazimColors.Leaf,
        onPrimary = NamazimColors.Card,
        primaryContainer = NamazimColors.LeafLight,
        onPrimaryContainer = NamazimColors.Text,
        secondary = NamazimColors.Drop,
        onSecondary = NamazimColors.Card,
        secondaryContainer = NamazimColors.DropLight,
        onSecondaryContainer = NamazimColors.Text,
        background = NamazimColors.Cream,
        onBackground = NamazimColors.Text,
        surface = NamazimColors.Card,
        onSurface = NamazimColors.Text,
        onSurfaceVariant = NamazimColors.TextSecondary,
        outline = NamazimColors.Border,
        outlineVariant = NamazimColors.Border,
        error = NamazimColors.Muted,
        onError = NamazimColors.Card,
    )

/** Başlıkların gömülü yazı tipi (G-192): Lora, orta kalınlık (500). Değişken ağırlıklı tek dosya. */
@Composable
fun loraFamily(): FontFamily =
    FontFamily(
        Font(
            Res.font.lora,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Medium.weight)),
        ),
    )

/**
 * Yazı stilleri: başlıklar Lora, metin sistem yazı tipi (G-188). Boyutlar sp: sistem yazı boyutuna uyar.
 * Değerler onaylanan tasarımdan (docs/tasarim/html).
 */
@Composable
private fun namazimTypography(): Typography {
    val lora = loraFamily()
    val base = Typography()
    return base.copy(
        headlineMedium = TextStyle(fontFamily = lora, fontWeight = FontWeight.Medium, fontSize = 26.sp),
        headlineSmall = TextStyle(fontFamily = lora, fontWeight = FontWeight.Medium, fontSize = 24.sp),
        titleLarge = TextStyle(fontFamily = lora, fontWeight = FontWeight.Medium, fontSize = 20.sp),
        titleMedium = TextStyle(fontFamily = lora, fontWeight = FontWeight.Medium, fontSize = 18.sp),
    )
}

@Composable
fun NamazimTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = NamazimColorScheme, typography = namazimTypography(), content = content)
}
