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
        long total = 0;
        for (int year : new int[] {2026, 2027, 2028, 2031, 2100}) {
            LocalDate start = LocalDate.of(year, 1, 1);
            for (int i = 0; i < start.lengthOfYear(); i++) {
                LocalDate date = start.plusDays(i);
                var selection = highlights.forDay(date, null, v2);
                assertNotNull("Data sem destaque: " + date, selection);
                var art = (selection.reuse ? v2 : editorial).forTitle(selection.artworkTitle);
                assertNotNull("Arte inexistente: " + selection.title, art);
                if (!selection.reuse && seen.add(art.id)) {
                    byte[] payload = art.readBytes(Files.newInputStream(path(DailySaintHighlights.ROOT, art.file)));
                    assertEquals("RIFF", new String(payload, 0, 4, StandardCharsets.US_ASCII));
                    assertEquals("WEBP", new String(payload, 8, 4, StandardCharsets.US_ASCII));
                    total += payload.length;
                }
            }
        }
        assertEquals(170, seen.size());
        assertTrue("Limite de peso das imagens novas", total < 9L * 1024 * 1024);
    }

    @Test public void keepsFixedDatesAcrossYearsAndTreatsLeapDaySeparately() throws IOException {
        var h = highlights();
        assertSame(h.forDate(LocalDate.of(2026, 10, 4)), h.forDate(LocalDate.of(2031, 10, 4)));
        assertEquals("São Francisco de Assis", h.forDate(LocalDate.of(2031, 10, 4)).title);
        var leap = h.forDate(LocalDate.of(2028, 2, 29));
        assertEquals("Santo Augusto Chapdelaine", leap.title);
        assertSame(leap, h.forDate(LocalDate.of(2032, 2, 29)));
        assertNotSame(leap, h.forDate(LocalDate.of(2029, 2, 28)));
        assertSame(h.forDate(LocalDate.of(2028, 3, 1)), h.forDate(LocalDate.of(2029, 3, 1)));
        assertEquals("Santo Antônio de Pádua", h.forDate(LocalDate.of(2031, 6, 13)).title);
        assertEquals("São Pascoal Bailão", h.forDate(LocalDate.of(2031, 5, 17)).title);
    }

    @Test public void avoidsOnlyDuplicatesAndPreservesDifferentLiturgicalArt() throws IOException {
        var h = highlights();
        var v2 = artwork(SaintArtworkIndex.ROOT);
        LocalDate date = LocalDate.of(2027, 6, 5);
        var day = calendar(2027).get(date.getDayOfYear() - 1);
        assertNull(h.forDay(date, day, v2)); // A memória facultativa já mostra São Bonifácio.
        LocalDate dec = LocalDate.of(2026, 12, 27);
        var family = calendar(2026).get(dec.getDayOfYear() - 1);
        assertEquals("Sagrada Família de Jesus, Maria e José", family.primary.title);
        assertSame(h.forDate(dec), h.forDay(dec, family, v2));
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
