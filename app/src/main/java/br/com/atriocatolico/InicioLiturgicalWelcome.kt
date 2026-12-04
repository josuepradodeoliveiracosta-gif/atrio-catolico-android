package br.com.atriocatolico

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.atriocatolico.LiturgicalCalendarBR.Season

@Composable
internal fun InicioLiturgicalWelcome(
    day: LiturgicalCalendarBR.Day, greetingText: String, message: String, greeting: String,
) {
    val art = when (day.season) {
        Season.ADVENT -> R.drawable.inicio_vitral_advento
        Season.CHRISTMAS -> R.drawable.inicio_vitral_natal
        Season.ORDINARY -> R.drawable.inicio_vitral_comum
        Season.LENT -> R.drawable.inicio_vitral_quaresma
        Season.TRIDUUM -> R.drawable.inicio_vitral_triduo
        Season.EASTER -> R.drawable.inicio_vitral_pascal
        Season.ATRIO -> R.drawable.inicio_vitral_institucional
    }
    val colors = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag("atrio-welcome"),
        colors = CardDefaults.cardColors(
            containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = maxWidth >= 320.dp && LocalDensity.current.fontScale <= 1.3f
            val artWidth = (maxWidth * .39f).coerceAtMost(156.dp)
            val image: @Composable (Modifier) -> Unit = { modifier ->
                Image(painterResource(art), contentDescription = null, contentScale = ContentScale.FillBounds,
                    modifier = modifier.testTag("atrio-inicio-art-${day.season.name}").drawWithContent {
                        drawContent()
                        // Positions are normalized in the compact Advent illustration; the first candle is in the art.
                        if (day.season == Season.ADVENT && day.candles > 1) {
                            for ((x, y) in listOf(.400f to .433f, .614f to .391f, .822f to .444f)
                                .take((day.candles - 1).coerceIn(0, 3))) {
                                val center = Offset(size.width * x, size.height * y)
                                drawOval(Color(0xFFFFAC37),
                                    Offset(center.x - size.width * .019f, center.y - size.height * .055f),
                                    Size(size.width * .038f, size.height * .093f))
                                drawOval(Color(0xFFFFE9A0),
                                    Offset(center.x - size.width * .010f, center.y - size.height * .025f),
                                    Size(size.width * .020f, size.height * .060f))
                            }
                        }
                        val dim = when {
                            day.feast == "Sábado Santo" -> .54f
                            greeting == "Boa noite" -> .32f
                            greeting == "Boa tarde" -> .12f
                            else -> 0f
                        }
                        drawRect(Color.Black.copy(alpha = dim))
                    })
            }
            val text: @Composable (Modifier) -> Unit = { modifier ->
                Column(modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(greetingText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(listOf(day.season.title, day.feast).filter(String::isNotBlank).joinToString(" · "),
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(message, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (wide) {
                Row(Modifier.fillMaxWidth().testTag("atrio-inicio-welcome-inline"),
                    verticalAlignment = Alignment.CenterVertically) {
                    image(Modifier.width(artWidth).height(112.dp))
                    text(Modifier.weight(1f))
                }
            } else {
                Column(Modifier.fillMaxWidth().testTag("atrio-inicio-welcome-stacked"),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    image(Modifier.width(124.dp).height(92.dp))
                    text(Modifier.fillMaxWidth())
                }
            }
        }
    }
}
