package br.com.atriocatolico;

import org.junit.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.io.StringReader;
import java.time.LocalDate;
import java.util.Map;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.Assert.*;

public class SaintOfDayContentTest {
    private Path raw(String file) {
        var fromApp = Path.of("src/main/res/raw").resolve(file);
        return Files.isRegularFile(fromApp) ? fromApp : Path.of("app").resolve(fromApp);
    }

    private Map<String, SaintOfDayContent.Note> notes() throws IOException {
        return SaintOfDayContent.read(Files.newBufferedReader(raw("santo_do_dia_conteudo.tsv"),
            StandardCharsets.UTF_8));
    }

    private List<BrazilianLiturgicalObservances.DateEntry> calendar(int year) throws IOException {
        return BrazilianLiturgicalObservances.readYear(Files.newBufferedReader(raw("calendario_br_" + year + ".tsv"),
            StandardCharsets.UTF_8), year);
    }

    @Test public void everyNonFerialCelebrationInBothYearsHasAnEditorialNote() throws IOException {
        var notes = notes();
        for (int year : new int[]{2026, 2027}) {
            var entries = calendar(year);
            assertEquals(365, entries.size());
            for (var day : entries) {
                Stream.concat(Stream.of(day.primary), day.alternatives.stream()).forEach(event -> {
                    if (event.rank == BrazilianLiturgicalObservances.Rank.WEEKDAY ||
                        event.rank == BrazilianLiturgicalObservances.Rank.SUNDAY) return;
                    var note = SaintOfDayContent.forTitle(notes, event.title);
                    assertNotNull(day.date + " " + event.title, note);
                    assertFalse(note.history.isBlank());
                    assertFalse(note.reflection.isBlank());
                });
            }
        }
    }

    @Test public void optionalMemorialsDoNotReplaceThePrincipalAndEachHasContent() throws IOException {
        var entries = calendar(2027);
        var notes = notes();
        var day = entries.get(LocalDate.of(2027, 6, 5).getDayOfYear() - 1);
        assertEquals(BrazilianLiturgicalObservances.Rank.WEEKDAY, day.primary.rank);
        assertEquals(2, day.alternatives.size());
        assertNotEquals(SaintOfDayContent.forTitle(notes, day.alternatives.get(0).title).history,
            SaintOfDayContent.forTitle(notes, day.alternatives.get(1).title).history);
        var sunday = entries.get(LocalDate.of(2027, 10, 3).getDayOfYear() - 1);
        assertEquals(BrazilianLiturgicalObservances.Rank.SUNDAY, sunday.primary.rank);
        assertTrue(sunday.alternatives.isEmpty());
        assertNull(SaintOfDayContent.forTitle(notes, sunday.primary.title));
    }

    @Test public void aliasesCannotSilentlyOverwriteAnExistingNote() {
        assertThrows(IllegalArgumentException.class, () ->
            SaintOfDayContent.read(new StringReader("São João\tHistória\tReflexão\nSao Joao\tOutra\tOutra")));
    }
}
