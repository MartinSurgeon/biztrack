package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Colours of a [ColorCard]: the same in light and dark mode. ThemeTest checks the text on each. */
enum class CardSkin(val base: Color, val outer: Color, val inner: Color, val text: Color, val label: Color) {
    /** All sales. */
    VIOLET(Color(0xFF3A22B0), Color(0xFF5A3FE0), Color(0xFF7C62F5), Color.White, Color(0xFFE2DBFF)),
    /** Money customers still owe. */
    ORANGE(Color(0xFFFF7A4D), Color(0xFFFF9166), Color(0xFFFFAB87), Color(0xFF2E0F00), Color(0xFF4D1C05)),
    /** Money in. */
    GREEN(Color(0xFF0D6B4B), Color(0xFF107A56), Color(0xFF1C9368), Color.White, Color(0xFFDCF8EC))
}

/** A small label and value at the bottom of a [ColorCard]. */
data class CardFact(val label: String, val value: String, val masked: Boolean = false)

/**
 * The big coloured card for one figure: title and eye, the amount, and up to two facts along the bottom, the second
 * in the right corner. With [onClick] the whole card is a button, and an arrow beside the title shows it.
 */
@Composable
fun ColorCard(
    skin: CardSkin,
    title: String,
    amount: String,
    masked: Boolean,
    facts: List<CardFact>,
    modifier: Modifier = Modifier,
    minHeight: Dp = 158.dp,
    eyeTag: String? = null,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .drawBehind {
                drawRect(skin.base)
                drawCircle(skin.outer, 150.dp.toPx(), Offset(size.width - 40.dp.toPx(), 0f))
                drawCircle(skin.inner, 105.dp.toPx(), Offset(size.width - 15.dp.toPx(), 0f))
            }
            .then(if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = minHeight)
            .padding(start = 22.dp, end = 8.dp, top = 6.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = skin.text)
                if (onClick != null) Icon(AppIcons.ChevronRight, contentDescription = null, tint = skin.text, modifier = Modifier.padding(start = 3.dp).size(16.dp))
                Spacer(Modifier.weight(1f))
                FiguresToggleButton(tint = skin.text, modifier = if (eyeTag != null) Modifier.testTag(eyeTag) else Modifier)
            }
            Text(
                amount,
                style = MaterialTheme.typography.displayMedium.copy(
                    // Long sums step down in size; hidden ones need room between the dots.
                    fontSize = when { amount.length <= 13 -> 33.sp; amount.length <= 16 -> 27.sp; else -> 22.sp },
                    letterSpacing = if (masked) 1.sp else (-1).sp
                ),
                color = skin.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 12.dp).maskedSemantics(masked)
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, end = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            facts.forEachIndexed { i, fact ->
                val corner = i > 0
                Column(Modifier.weight(1f, fill = false).padding(start = if (corner) 12.dp else 0.dp),
                    horizontalAlignment = if (corner) Alignment.End else Alignment.Start) {
                    Text(fact.label, style = MaterialTheme.typography.bodySmall, color = skin.label, maxLines = 1)
                    Text(fact.value, style = MaterialTheme.typography.titleMedium, color = skin.text, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.maskedSemantics(fact.masked))
                }
            }
        }
    }
}
