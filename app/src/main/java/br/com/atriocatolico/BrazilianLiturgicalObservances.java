package br.com.atriocatolico;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.time.LocalDate;
import java.time.Year;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Dated celebrations (including optional memorials), independent of the app's theme. */
final class BrazilianLiturgicalObservances {
    enum Rank {
        SOLEMNITY("Solenidade"), FEAST("Festa"), MEMORIAL("Memória"),
        OPTIONAL_MEMORIAL("Memória facultativa"), WEEKDAY("Dia de semana"), SUNDAY("Domingo");

        final String label;

        Rank(String label) { this.label = label; }

        static Rank fromSource(String value) {
            return valueOf(value.replace('-', '_').toUpperCase(java.util.Locale.ROOT));
        }
    }

    static final class Observance {
        final Rank rank;
        final String title;

        Observance(String rank, String title) {
            if (title.trim().isEmpty()) throw new IllegalArgumentException("Celebração sem título");
            this.rank = Rank.fromSource(rank);
            this.title = title;
        }
    }

    static final class DateEntry {
        final LocalDate date;
        final Observance primary;
        final List<Observance> alternatives;

        DateEntry(LocalDate date, Observance primary, List<Observance> alternatives) {
            this.date = date;
            this.primary = primary;
            this.alternatives = Collections.unmodifiableList(alternatives);
        }
    }

    /** Reject incomplete years and displaced or repeated civil days rather than showing bad dates. */
    static List<DateEntry> readYear(Reader source, int year) throws IOException {
        final int days = Year.of(year).length();
        final List<DateEntry> entries = new ArrayList<>(days);
        try (BufferedReader reader = new BufferedReader(source)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] columns = line.split("\t", -1);
                if (entries.size() >= days || columns.length < 3 || columns.length % 2 == 0) {
                    throw new IllegalArgumentException("Linha inválida no calendário: " + (entries.size() + 1));
                }
                LocalDate date = LocalDate.parse(columns[0]);
                if (!date.equals(LocalDate.ofYearDay(year, entries.size() + 1))) {
                    throw new IllegalArgumentException("Data fora de sequência: " + date);
                }
                List<Observance> alternatives = new ArrayList<>();
                for (int i = 3; i < columns.length; i += 2) {
                    alternatives.add(new Observance(columns[i], columns[i + 1]));
                }
                entries.add(new DateEntry(date, new Observance(columns[1], columns[2]), alternatives));
            }
        }
        if (entries.size() != days) throw new IllegalArgumentException("Calendário anual incompleto: " + year);
        return Collections.unmodifiableList(entries);
    }

    private BrazilianLiturgicalObservances() {}
}
