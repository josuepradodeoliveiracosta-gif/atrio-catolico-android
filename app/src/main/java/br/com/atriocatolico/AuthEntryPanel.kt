package br.com.atriocatolico

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Presentation tokens from the Create account panel, independent of liturgical backdrops. */
internal object AuthEntryPanelStyle {
    val Surface = Color(0xFF211922)
    val Heading = Color(0xFFFFE4AA)
    val Body = Color(0xFFFFF5E6)
    val Outline = Color(0xFFD9B97B)
    val Error = Color(0xFFFFB4AB)
    val Primary = Color(0xFFFFEAC5)
    val Pressed = Color(0xFFDEC38F)
    val Disabled = Color(0xFF50434B)
    val OnDisabled = Color(0xFFE5D9D2)
    val PanelShape = RoundedCornerShape(20.dp)
    val ButtonShape = RoundedCornerShape(50)
    const val Alpha = .86f

    @Composable
    fun primaryColors(pressed: Boolean = false) = ButtonDefaults.buttonColors(
        containerColor = if (pressed) Pressed else Primary, contentColor = Surface,
        disabledContainerColor = Disabled, disabledContentColor = OnDisabled
    )
}

@Composable
internal fun AuthEntryPanel(
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth().testTag(tag),
        color = AuthEntryPanelStyle.Surface.copy(alpha = AuthEntryPanelStyle.Alpha),
        contentColor = AuthEntryPanelStyle.Body,
        shape = AuthEntryPanelStyle.PanelShape,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
internal fun AuthEntryPanelTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        modifier = modifier.fillMaxWidth(),
        color = AuthEntryPanelStyle.Heading,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        fontSize = 28.sp,
    )
}
