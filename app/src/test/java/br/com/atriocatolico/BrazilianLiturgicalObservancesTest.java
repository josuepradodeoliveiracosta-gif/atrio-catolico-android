package br.com.atriocatolico;

import org.junit.Test;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.List;

import static br.com.atriocatolico.BrazilianLiturgicalObservances.*;
import static org.junit.Assert.*;

public class BrazilianLiturgicalObservancesTest {
    private List<DateEntry> data(int year) throws IOException {
        var file = Paths.get("src/main/res/raw/calendario_br_" + year + ".tsv");
        if (!Files.isRegularFile(file)) file = Paths.get("app").resolve(file);
        return readYear(Files.newBufferedReader(file, StandardCharsets.UTF_8), year);
    }

    private DateEntry entry(List<DateEntry> entries, String date) {
        return entries.get(LocalDate.parse(date).getDayOfYear() - 1);
    }

    @Test public void twoCompleteCivilYearsInChronologicalOrder() throws IOException {
        for (int year : new int[]{2026, 2027}) {
            List<DateEntry> entries = data(year);
            assertEquals(365, entries.size());
            for (int i = 0; i < entries.size(); i++) {
                DateEntry day = entries.get(i);
                assertEquals(LocalDate.ofYearDay(year, i + 1), day.date);
                assertFalse(day.primary.title.isEmpty());
                assertTrue(day.alternatives.stream().allMatch(it ->
                    it.rank == Rank.OPTIONAL_MEMORIAL || it.rank == Rank.MEMORIAL));
            }
            assertEquals("Natal do Senhor", entry(entries, year + "-12-25").primary.title);
        }
    }

    @Test public void displaysBrazilianCelebrationsAndMultipleAlternatives() throws IOException {
        List<DateEntry> entries = data(2027);
        assertTrue(entry(entries, "2027-06-09").primary.title.contains("Anchieta"));
        assertTrue(entry(entries, "2027-07-09").primary.title.contains("Paulina"));
        assertTrue(entry(entries, "2027-08-13").primary.title.contains("Dulce"));
        assertEquals(Rank.SOLEMNITY, entry(entries, "2027-10-12").primary.rank);
        assertTrue(entry(data(2026), "2026-10-03").primary.title.contains("Mateus Moreira"));
        DateEntry october9 = entry(entries, "2027-10-09");
        assertEquals(Rank.WEEKDAY, october9.primary.rank);
        assertEquals(3, october9.alternatives.size());
        assertTrue(october9.alternatives.stream().anyMatch(it ->
            it.title.equals("São João Henrique Newman") && it.rank == Rank.OPTIONAL_MEMORIAL));
    }

    @Test public void precedenceAndTransfersKeepTheirRealCivilDate() throws IOException {
        List<DateEntry> entries = data(2027);
        DateEntry ashes = entry(entries, "2027-02-10");
        assertEquals("Quarta-feira de Cinzas", ashes.primary.title);
        assertTrue(ashes.alternatives.isEmpty());
        assertTrue(entry(entries, "2027-03-28").primary.title.contains("Ressurreição"));
        assertEquals("Anunciação do Senhor", entry(entries, "2027-04-05").primary.title);
        assertTrue(entry(entries, "2027-07-04").primary.title.contains("Pedro e São Paulo"));
        assertEquals(Rank.SUNDAY, entry(entries, "2027-10-03").primary.rank);
        assertEquals("Todos os Santos", entry(entries, "2027-11-07").primary.title);
    }

    @Test public void rejectsIncompleteDuplicateOrMalformedDatasets() {
        assertThrows(IllegalArgumentException.class, () ->
            readYear(new StringReader("2027-01-01\tsolemnity\tSanta Maria\n"), 2027));
        assertThrows(IllegalArgumentException.class, () ->
            readYear(new StringReader("2027-01-01\tsolemnity\tSanta Maria\n2027-01-01\tweekday\tOutro\n"), 2027));
        assertThrows(IllegalArgumentException.class, () ->
            readYear(new StringReader("2027-01-01\tweekday\tDia normal\toptional-memorial\n"), 2027));
    }
}
