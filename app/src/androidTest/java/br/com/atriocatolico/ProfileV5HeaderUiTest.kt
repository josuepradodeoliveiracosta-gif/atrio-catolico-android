package br.com.atriocatolico

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test

class ProfileV5HeaderUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun updatesInPlaceFromTheSharedLiturgicalDayWithLargeText() {
        val day = mutableStateOf(LiturgicalCalendarBR.day(LocalDate.parse("2027-03-27")))
        compose.setContent {
            val physicalDensity = LocalDensity.current.density
            MaterialTheme {
                CompositionLocalProvider(LocalLiturgicalDay provides day.value,
                    LocalDensity provides Density(physicalDensity, 2f)) {
                    ProfileV5Header()
                }
            }
        }
        compose.onNodeWithTag("atrio-profile-v5-season").assertTextEquals("Tríduo Pascal").assertIsDisplayed()
        compose.runOnIdle { day.value = LiturgicalCalendarBR.day(LocalDate.parse("2027-03-28")) }
        compose.onNodeWithTag("atrio-profile-v5-season").assertTextEquals("Tempo Pascal").assertIsDisplayed()
        compose.onNodeWithText("Cristo ressuscitou. A vida venceu.").assertIsDisplayed()
        compose.onNodeWithText("Tríduo Pascal").assertDoesNotExist()
    }

    @Test fun redAccentDoesNotReplaceTheNameOrMessageOfLent() {
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLiturgicalDay provides
                    LiturgicalCalendarBR.day(LocalDate.parse("2027-03-21"))) {
                    ProfileV5Header()
                }
            }
        }
        compose.onNodeWithTag("atrio-profile-v5-season").assertTextEquals("Quaresma")
        compose.onNodeWithText("Tempo de oração e conversão.").assertIsDisplayed()
    }
}
