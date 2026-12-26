package com.kadir.namazim.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadir.namazim.theme.NamazimColors
import com.kadir.namazim.theme.NamazimIcons

@Composable
internal fun Title(
    text: String,
    size: Int,
) {
    Text(
        text,
        style = MaterialTheme.typography.headlineMedium.copy(fontSize = size.sp, lineHeight = (size * 1.2f).sp),
        color = NamazimColors.Text,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
internal fun Body(
    text: String,
    size: Int = 16,
) {
    Text(
        text,
        style = TextStyle(fontSize = size.sp, lineHeight = (size * 1.55f).sp),
        color = NamazimColors.TextSecondary,
    )
}

@Composable
internal fun Note(text: String) {
    Text(
        text,
        style = TextStyle(fontSize = 13.sp, lineHeight = 20.sp, textAlign = TextAlign.Center),
        color = NamazimColors.TextSecondary,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** 2. adımın seçenek kartı: yeşil daire içinde simge, başlık ve alt yazı. */
@Composable
internal fun OptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .background(NamazimColors.Card, CardShape)
                .border(1.dp, NamazimColors.Border, CardShape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        IconBadge(icon, 44.dp)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = NamazimColors.Text)
            Text(subtitle, fontSize = 14.sp, color = NamazimColors.TextSecondary)
        }
    }
}

/** 4. adımın kartı: simge + başlık, açıklama, altında eylem. */
@Composable
internal fun SetupCard(
    icon: ImageVector,
    title: String,
    text: String,
    action: @Composable () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(NamazimColors.Card, CardShape)
                .border(1.dp, NamazimColors.Border, CardShape)
                .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(icon, 40.dp)
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = NamazimColors.Text,
                modifier = Modifier.semantics { heading() },
            )
        }
        Text(text, style = TextStyle(fontSize = 14.sp, lineHeight = 21.sp), color = NamazimColors.TextSecondary)
        action()
    }
}

@Composable
internal fun IconBadge(
    icon: ImageVector,
    size: Dp,
) {
    Box(
        modifier = Modifier.size(size).background(NamazimColors.LeafLight, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = NamazimColors.Leaf, modifier = Modifier.size(22.dp))
    }
}

@Composable
internal fun SmallButton(
    text: String,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 44.dp),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, NamazimColors.Leaf),
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = NamazimColors.Leaf)
    }
}

/** Kartta tamamlanmış adım: yeşil ✓ ve kısa yazı (alarm izni verildi, vakit satırı açık). */
@Composable
internal fun DoneLabel(text: String) {
    Row(
        modifier = Modifier.heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(NamazimIcons.Check, null, tint = NamazimColors.Leaf, modifier = Modifier.size(18.dp))
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = NamazimColors.Leaf)
    }
}

private val CardShape = RoundedCornerShape(24.dp)
