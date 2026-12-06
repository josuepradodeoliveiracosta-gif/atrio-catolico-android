package br.com.atriocatolico;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** A selection for devotion only. It never creates, moves or overrides a liturgical observance. */
final class DailySaintHighlights {
    static final String ROOT = "santo-do-dia-destaques/";
    static final class Entry {
        final boolean reuse;
        final String artworkTitle;
        final String title;
        final String history;
        final String reflection;
        final String source;

        Entry(String[] row) {
            if ((!row[1].equals("V2") && !row[1].equals("N")) || row[2].isEmpty() || row[3].isEmpty())
                throw new IllegalArgumentException("Destaque inválido");
            reuse = row[1].equals("V2");
            artworkTitle = row[2];
            title = row[3];
            history = row[4];
            reflection = row[5];
            source = row[6];
            if (!reuse && (history.isEmpty() || reflection.isEmpty() || source.isEmpty()))
                throw new IllegalArgumentException("Destaque editorial sem fonte ou conteúdo");
            if (!source.isEmpty()) {
                var uri = java.net.URI.create(source);
                String host = uri.getHost();
                if (!"https".equals(uri.getScheme()) || uri.getUserInfo() != null || host == null ||
                    !java.util.Arrays.asList("www.vaticannews.va", "www.vaticanstate.va",
                        "www.arquidiocesedefortaleza.org.br", "www.liturgia.pt", "liturgia.pt").contains(host))
                    throw new IllegalArgumentException("Fonte do destaque inválida");
            }
        }
    }

    private final Map<MonthDay, Entry> byDay;

    private DailySaintHighlights(Map<MonthDay, Entry> entries) {
        byDay = Collections.unmodifiableMap(entries);
    }

    Entry forDay(LocalDate date, BrazilianLiturgicalObservances.DateEntry liturgy, SaintArtworkIndex v2) {
        Entry highlight = forDate(date);
        if (liturgy == null) return highlight;
        if (!date.equals(liturgy.date)) return null;
        if (highlight == null || !highlight.reuse || v2 == null) return highlight;
        var fixedArt = v2.forTitle(highlight.artworkTitle);
        if (fixedArt == null) return highlight;
        if (v2.forTitle(liturgy.primary.title) == fixedArt) return null;
        for (var option : liturgy.alternatives) {
            if (v2.forTitle(option.title) == fixedArt) return null;
        }
        return highlight;
    }

    Entry forDate(LocalDate date) {
        return byDay.get(MonthDay.from(date));
    }

    static DailySaintHighlights read(Reader source) throws IOException {
        Map<MonthDay, Entry> result = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(source)) {
            for (String line; (line = reader.readLine()) != null; ) {
                if (line.startsWith("#") || line.isEmpty()) continue;
                String[] row = line.split("\t", -1);
                if (row.length == 4 && row[1].equals("V2")) {
                    row = java.util.Arrays.copyOf(row, 7);
                    java.util.Arrays.fill(row, 4, 7, "");
                }
                if (row.length != 7 || !row[0].matches("[0-9]{2}-[0-9]{2}"))
                    throw new IllegalArgumentException("Data do destaque inválida");
                if (result.putIfAbsent(MonthDay.parse("--" + row[0]), new Entry(row)) != null)
                    throw new IllegalArgumentException("Destaque duplicado");
            }
        }
        return new DailySaintHighlights(result);
    }
}
