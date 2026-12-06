package br.com.atriocatolico;

import static org.junit.Assert.*;
import java.time.LocalDate;
import org.junit.Test;

public class DailyHomePreviewTest {
    @Test public void previewEndsWithLiteralDotsAndHasRealContinuation() {
        String paragraph = "O segundo domingo do Advento convida a preparar o caminho do Senhor. Nesta semana, podemos acolher.";
        String teaser = DailyHomePreview.teaser(paragraph);
        assertNotNull(teaser);
        assertTrue(teaser.endsWith("..."));
        String prefix = teaser.substring(0, teaser.length() - 3);
        assertTrue(paragraph.startsWith(prefix));
        assertTrue(paragraph.length() > prefix.length());
    }

    @Test public void noPreviewWhenContentIsMissingShortOrHasNoRemainingWords() {
        assertNull(DailyHomePreview.teaser(null));
        assertNull(DailyHomePreview.teaser("     "));
        assertNull(DailyHomePreview.teaser("Leia este texto."));
        assertNull(DailyHomePreview.teaser("Sentença com um trecho curto e só sinais no final      ......."));
    }

    @Test public void editorialParagraphDependsOnDateAndPrimaryCelebration() {
        var sunday = LocalDate.of(2026, 12, 6);
        assertNotNull(DailyHomePreview.teaser(DailyHomePreview.liturgyIntro(sunday, "Domingo II do Advento")));
        assertNull(DailyHomePreview.liturgyIntro(sunday, "São Nicolau"));
        assertNull(DailyHomePreview.liturgyIntro(sunday.plusDays(1), "Santo Ambrósio, bispo e doutor da Igreja"));
        assertNull(DailyHomePreview.liturgyIntro(sunday, null));
        assertNotNull(DailyHomePreview.liturgyIntro(LocalDate.of(2027, 2, 10), "Quarta-feira de Cinzas"));
    }
}
