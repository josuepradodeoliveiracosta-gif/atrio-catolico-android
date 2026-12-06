package br.com.atriocatolico;

import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A ilustração é identificada pelo título que o calendário carregou, nunca pelo dia do mês. */
final class SaintArtworkIndex {
    static final String ROOT = "santo-do-dia-v2/";
    private static final int PACK_LIMIT = 246_000;
    private static final int ART_LIMIT = 160_000;

    static final class Art {
        final String id;
        final String file;
        final int offset;
        final int length;
        final String name;

        Art(String[] row) {
            id = row[1];
            if (!id.matches("[0-9]{3}-[a-z0-9-]+") || !row[2].matches("[0-9]{2}")
                || row[5].trim().isEmpty()) throw new IllegalArgumentException("Identificação de arte");
            file = "v2-" + row[2] + ".bin";
            offset = Integer.parseInt(row[3]);
            length = Integer.parseInt(row[4]);
            if (offset < 0 || length < 12 || length > ART_LIMIT || offset > PACK_LIMIT - length)
                throw new IllegalArgumentException("Faixa de arte inválida");
            name = row[5];
        }

        // AssetManager abre o pacote lendo localmente; somente os bytes da arte pedida são decodificados.
        byte[] readBytes(InputStream source) throws IOException {
            try (DataInputStream stream = new DataInputStream(source)) {
                if (stream.skipBytes(offset) != offset) throw new EOFException("Pacote de arte truncado");
                byte[] data = new byte[length];
                stream.readFully(data);
                return data;
            }
        }
    }

    private final Map<String, Art> byTitle;
    private final Map<String, List<Art>> byGroup;

    private SaintArtworkIndex(Map<String, Art> titles, Map<String, List<Art>> groups) {
        byTitle = titles;
        byGroup = groups;
    }

    Art forTitle(String calendarTitle) {
        return byTitle.get(calendarTitle);
    }

    List<Art> members(Art group) {
        return byGroup.getOrDefault(group.id, Collections.emptyList());
    }

    static SaintArtworkIndex read(Reader source) throws IOException {
        Map<String, Art> all = new HashMap<>();
        Map<String, Art> titles = new HashMap<>();
        Map<String, List<Art>> groups = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(source)) {
            for (String line; (line = reader.readLine()) != null; ) {
                if (line.startsWith("#") || line.isEmpty()) continue;
                String[] row = line.split("\t", -1);
                if (row.length == 6 && row[0].equals("A")) {
                    Art art = new Art(row);
                    if (all.putIfAbsent(art.id, art) != null)
                        throw new IllegalArgumentException("Arte duplicada");
                } else if (row.length == 3 && row[0].equals("T")) {
                    Art art = all.get(row[2]);
                    if (row[1].trim().isEmpty() || art == null || titles.putIfAbsent(row[1], art) != null)
                        throw new IllegalArgumentException("Título sem arte ou duplicado");
                } else if (row.length == 3 && row[0].equals("G")) {
                    Art art = all.get(row[2]);
                    if (!all.containsKey(row[1]) || art == null || row[1].equals(row[2]))
                        throw new IllegalArgumentException("Membro sem arte válida");
                    List<Art> members = groups.computeIfAbsent(row[1], id -> new ArrayList<>());
                    if (members.contains(art)) throw new IllegalArgumentException("Membro duplicado");
                    members.add(art);
                } else {
                    throw new IllegalArgumentException("Índice de arte inválido");
                }
            }
        }
        groups.replaceAll((id, members) -> Collections.unmodifiableList(members));
        return new SaintArtworkIndex(Collections.unmodifiableMap(titles), Collections.unmodifiableMap(groups));
    }
}
