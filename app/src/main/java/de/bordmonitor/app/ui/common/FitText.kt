package de.bordmonitor.app.ui.common

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Einzeiliger Text, der so groß wird, wie der Platz erlaubt, höchstens [maxFontSize].
 * Großer Bildschirm: große Ziffern. Kleiner Bildschirm: nichts wird abgeschnitten.
 */
@Composable
fun FitText(
    text: AnnotatedString,
    maxFontSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.SemiBold,
    minFontSize: TextUnit = 12.sp,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.CenterStart) {
        val measurer = rememberTextMeasurer()
        val maxW = constraints.maxWidth
        val maxH = constraints.maxHeight
        val size = remember(text, maxW, maxH, maxFontSize, fontWeight) {
            var s = maxFontSize.value
            while (s > minFontSize.value) {
                val r = measurer.measure(
                    text,
                    style = TextStyle(fontSize = s.sp, fontWeight = fontWeight),
                    maxLines = 1,
                    softWrap = false,
                )
                if (r.size.width <= maxW && r.size.height <= maxH) break
                s -= 2f
            }
            s.coerceAtLeast(minFontSize.value).sp
        }
        Text(text, fontSize = size, fontWeight = fontWeight, color = color, maxLines = 1, softWrap = false)
    }
}
