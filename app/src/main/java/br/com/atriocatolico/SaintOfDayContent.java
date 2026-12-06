package br.com.atriocatolico;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Collections;

/** Editorial content has no dates: all assignments and liturgical ranks come from the calendar. */
final class SaintOfDayContent {
    static final class Note {
        final String history;
        final String reflection;
        Note(String history, String reflection) {
            this.history = history;
            this.reflection = reflection;
        }
    }

    static String key(String title) {
        return Normalizer.normalize(title.split(",", 2)[0], Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "")
            .replace('’', '\'')
            .toLowerCase(Locale.ROOT).trim();
    }

    static Map<String, Note> read(Reader source) throws IOException {
        Map<String, Note> notes = new HashMap<>();
        try (BufferedReader input = new BufferedReader(source)) {
            String line;
            while ((line = input.readLine()) != null) {
                if (line.trim().isEmpty() || line.startsWith("#")) continue;
                String[] fields = line.split("\t", -1);
                if (fields.length != 3 || fields[1].trim().isEmpty() || fields[2].trim().isEmpty())
                    throw new IllegalArgumentException("Nota do santoral inválida");
                Note note = new Note(fields[1], fields[2]);
                for (String alias : fields[0].split("\\|")) {
                    String key = key(alias);
                    if (key.isEmpty() || notes.put(key, note) != null)
                        throw new IllegalArgumentException("Título duplicado no santoral: " + alias);
                }
            }
        }
        return Collections.unmodifiableMap(notes);
    }

    static Note forTitle(Map<String, Note> notes, String calendarTitle) {
        return notes.get(key(calendarTitle));
    }

    private SaintOfDayContent() {}
}
