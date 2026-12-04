package br.com.atriocatolico

import android.annotation.SuppressLint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** The optional drawables are packaged in the authorized QA overlay, never fetched. */
@SuppressLint("DiscouragedApi")
@Composable
internal fun ProfileV5Header(modifier: Modifier = Modifier) {
    val day = LocalLiturgicalDay.current
    val motif = ProfileV5ThemePolicy.resolve(day)
    val shade = if (day.red) ProfileV5ThemePolicy.Motif.TRIDUUM else motif
    val context = LocalContext.current
    val imageId = remember(context, motif) {
        context.resources.getIdentifier(motif.resourceName, "drawable", context.packageName)
    }
    val colors = listOf(Color(shade.surface), Color(shade.light))
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Brush.horizontalGradient(colors)).padding(16.dp)
            .testTag("atrio-profile-v5-header")
    ) {
        val horizontal = imageId != 0 && maxWidth >= 280.dp && fontScale <= 1.3f
        if (horizontal) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ProfileV5HeaderText(day.season.title, motif.message, Modifier.weight(1f))
                ProfileV5Art(imageId)
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ProfileV5HeaderText(day.season.title, motif.message)
                if (imageId != 0) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    ProfileV5Art(imageId)
                }
            }
        }
    }
}

@Composable
private fun ProfileV5HeaderText(title: String, message: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
            color = Color(0xFFF3E7DD), modifier = Modifier.testTag("atrio-profile-v5-season"))
        Text("Paz e bem", style = MaterialTheme.typography.headlineSmall,
            fontFamily = FontFamily.Serif, color = Color(0xFFFFFAF3))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFF3E7DD))
    }
}

@Composable
private fun ProfileV5Art(imageId: Int) {
    Image(painterResource(imageId), contentDescription = null, contentScale = ContentScale.Fit,
        modifier = Modifier.size(92.dp, 156.dp).testTag("atrio-profile-v5-art"))
}
