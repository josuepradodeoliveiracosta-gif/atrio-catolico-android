package br.com.atriocatolico;

import org.junit.Test;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import static org.junit.Assert.*;

public class DailySaintHighlightsTest {
    private Path main() {
        var fromApp = Path.of("src/main");
        return Files.isDirectory(fromApp.resolve("assets/" + DailySaintHighlights.ROOT))
            ? fromApp : Path.of("app").resolve(fromApp);
    }

    private Path path(String dir, String file) {
        return main().resolve("assets").resolve(dir).resolve(file);
    }

    private List<BrazilianLiturgicalObservances.DateEntry> calendar(int year) throws IOException {
        var file = main().resolve("res/raw/calendario_br_" + year + ".tsv");
        return BrazilianLiturgicalObservances.readYear(Files.newBufferedReader(file), year);
    }

    private SaintArtworkIndex artwork(String dir) throws IOException {
        return SaintArtworkIndex.read(Files.newBufferedReader(path(dir, "indice.tsv")));
    }

    private DailySaintHighlights highlights() throws IOException {
        return DailySaintHighlights.read(Files.newBufferedReader(path(DailySaintHighlights.ROOT, "destaques.tsv")));
    }

    @Test public void coversBothYearsWithoutReplacingTheirLiturgicalObservances() throws IOException {
        var v2 = artwork(SaintArtworkIndex.ROOT);
        var editorial = artwork(DailySaintHighlights.ROOT);
        var highlights = highlights();
        var seen = new HashSet<String>();
        int reused = 0;
        long total = 0;
        for (int year : new int[] {2026, 2027}) {
            var days = calendar(year);
            assertEquals(365, days.size());
            int filled = 0;
            for (var day : days) {
                var selection = highlights.forDay(day.date, day, v2);
                boolean hasLiturgicalArt = v2.forTitle(day.primary.title) != null
                    || day.alternatives.stream().anyMatch(e -> v2.forTitle(e.title) != null);
                if (hasLiturgicalArt) {
                    assertNull("Não acrescentar outro santo: " + day.date, selection);
                    continue;
                }
                assertNotNull("Data sem destaque: " + day.date, selection);
                filled++;
                var art = (selection.reuse ? v2 : editorial).forTitle(selection.artworkTitle);
                assertNotNull("Arte inexistente: " + selection.title, art);
                if (selection.reuse) {
                    reused++;
                } else if (seen.add(art.id)) {
                    byte[] payload = art.readBytes(Files.newInputStream(path(DailySaintHighlights.ROOT, art.file)));
                    assertEquals("RIFF", new String(payload, 0, 4, StandardCharsets.US_ASCII));
                    assertEquals("WEBP", new String(payload, 8, 4, StandardCharsets.US_ASCII));
                    total += payload.length;
                }
            }
            assertEquals(year == 2026 ? 196 : 198, filled);
        }
        assertEquals(60, reused);
        assertEquals(168, seen.size());
        assertTrue("Limite de peso das imagens novas", total < 9L * 1024 * 1024);
    }

    @Test public void christmasKeepsItsTitleAndHighlightsAnastasiaSeparately() throws IOException {
        LocalDate date = LocalDate.of(2027, 12, 25);
        var day = calendar(2027).get(date.getDayOfYear() - 1);
        assertEquals("Natal do Senhor", day.primary.title);
        var v2 = artwork(SaintArtworkIndex.ROOT);
        var h = highlights().forDay(date, day, v2);
        assertNotNull(h);
        assertEquals("Santa Anastásia de Sírmio", h.title);
        assertNull(highlights().forDay(date.plusDays(1), day, v2));
    }

    @Test public void refusesUntrustedOrDuplicatedSources() {
        assertThrows(IllegalArgumentException.class, () -> DailySaintHighlights.read(new StringReader(
            "01-03\tN\tSanta X\tSanta X\tHistória breve\tReflexão\thttps://www.vaticannews.va@example.org/test")));
        String line = "01-03\tV2\tSanta X\tSanta X\t\t\t";
        assertThrows(IllegalArgumentException.class, () -> DailySaintHighlights.read(new StringReader(line+"\n"+line)));
    }
}
