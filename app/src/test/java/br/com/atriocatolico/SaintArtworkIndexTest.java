package br.com.atriocatolico;

import org.junit.Test;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashSet;

import static org.junit.Assert.*;

public class SaintArtworkIndexTest {
    private Path main() {
        var fromApp = Path.of("src/main");
        return Files.isDirectory(fromApp.resolve("assets/santo-do-dia-v2"))
            ? fromApp : Path.of("app").resolve(fromApp);
    }

    private Path artwork() {
        return main().resolve("assets/santo-do-dia-v2");
    }

    private SaintArtworkIndex index() throws IOException {
        return SaintArtworkIndex.read(Files.newBufferedReader(artwork().resolve("indice.tsv")));
    }

    @Test public void completeCollectionIsReachableFromBothCivilYearsAndAllAssetsAreValid() throws IOException {
        var index = index();
        var seen = new HashSet<String>();
        int total = 0;
        long imageBytes = 0;
        for (int year : new int[] {2026, 2027}) {
            var path = main().resolve("res/raw/calendario_br_" + year + ".tsv");
            var entries = BrazilianLiturgicalObservances.readYear(Files.newBufferedReader(path), year);
            assertEquals(365, entries.size());
            for (var day : entries) {
                var celebrations = new java.util.ArrayList<>(day.alternatives);
                celebrations.add(day.primary);
                for (var celebration : celebrations) {
                    var art = index.forTitle(celebration.title);
                    if (art == null) continue;
                    total++;
                    var peers = new java.util.ArrayList<>(index.members(art));
                    peers.add(art);
                    for (var photo : peers) {
                        if (!seen.add(photo.id)) continue;
                        byte[] webp = photo.readBytes(Files.newInputStream(artwork().resolve(photo.file)));
                        assertEquals("RIFF", new String(webp, 0, 4, StandardCharsets.US_ASCII));
                        assertEquals("WEBP", new String(webp, 8, 4, StandardCharsets.US_ASCII));
                        imageBytes += webp.length;
                    }
                }
            }
        }
        assertEquals(380, total);
        assertEquals(276, seen.size());
        assertTrue("A coleção inteira deve ocupar menos de 13 MiB", imageBytes < 13L * 1024 * 1024);
    }

    @Test public void artFollowsTheTransferredCelebrationAndNotTheDayOfTheMonth() throws IOException {
        var index = index();
        var path = main().resolve("res/raw/calendario_br_2027.tsv");
        var entries = BrazilianLiturgicalObservances.readYear(Files.newBufferedReader(path), 2027);
        var saints = entries.get(LocalDate.of(2027, 11, 7).getDayOfYear() - 1);
        assertNotNull(index.forTitle(saints.primary.title));
        assertEquals("Todos os Santos", index.forTitle(saints.primary.title).name);
        var ashes = entries.get(LocalDate.of(2027, 2, 10).getDayOfYear() - 1);
        assertNull(index.forTitle(ashes.primary.title));
        var group = index.forTitle("Santos Marta, Maria e Lázaro");
        assertEquals(3, index.members(group).size());
        assertTrue(index.members(group).stream().anyMatch(art -> art.name.equals("São Lázaro")));
    }

    @Test public void rejectsOutOfRangeAndTruncatedFiles() throws IOException {
        assertThrows(IllegalArgumentException.class, () ->
            SaintArtworkIndex.read(new StringReader("A\t001-teste\t00\t245999\t100\tTeste")));
        var ok = SaintArtworkIndex.read(new StringReader(
            "A\t001-teste\t00\t12\t20\tTeste\nT\tTeste\t001-teste"));
        assertThrows(IOException.class, () -> ok.forTitle("Teste").readBytes(new ByteArrayInputStream(new byte[30])));
    }
}
