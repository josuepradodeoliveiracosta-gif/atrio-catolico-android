package br.com.atriocatolico;

import java.time.LocalDate;
import java.util.regex.Pattern;

/** Short opening from the exact paragraph displayed in the reader. */
final class DailyHomePreview {
    private static final int MAX_OPENING = 53;
    private static final Pattern SPACE = Pattern.compile("[\\p{Z}\\s]+");
    private DailyHomePreview() {}

    static String teaser(String paragraph) {
        if (paragraph == null) return null;
        String text = SPACE.matcher(paragraph).replaceAll(" ").trim();
        if (text.length() <= MAX_OPENING) return null;
        int split = text.lastIndexOf(' ', MAX_OPENING);
        if (split < 20 || !text.substring(split).codePoints().anyMatch(Character::isLetterOrDigit))
            return null;
        String prefix = text.substring(0, split).replaceFirst("[,;:.!?…]+$", "");
        return prefix + "...";
    }

    /** Original editorial copy, never a reading or a devotional commemoration. */
    static String liturgyIntro(LocalDate date, String primary) {
        if ("Quarta-feira de Cinzas".equals(primary)
                && (date.equals(LocalDate.of(2026, 2, 18)) || date.equals(LocalDate.of(2027, 2, 10))))
            return "A Quarta-feira de Cinzas abre o tempo da Quaresma. A oração, o jejum e a partilha podem nos ajudar a olhar com mais sinceridade para aquilo que precisa mudar.";
        if (date.equals(LocalDate.of(2026, 11, 29)) && "Domingo I do Advento".equals(primary))
            return "O primeiro domingo do Advento abre um tempo de espera vigilante. Antes da pressa de dezembro, podemos reservar um momento para perceber quem precisa da nossa presença.";
        if (date.equals(LocalDate.of(2026, 12, 2)) && "Quarta-feira da Semana I do Advento".equals(primary))
            return "Nesta quarta-feira do Advento, a espera também passa pelo cuidado com quem tem fome. Vale perguntar o que podemos partilhar hoje, mesmo quando o que temos parece pouco.";
        if (date.equals(LocalDate.of(2026, 12, 6)) && "Domingo II do Advento".equals(primary))
            return "O segundo domingo do Advento convida a preparar o caminho do Senhor. Nesta semana, esse convite pode ganhar forma num gesto de reconciliação ou na atenção a quem tem ficado de lado.";
        if (date.equals(LocalDate.of(2026, 12, 13)) && "Domingo III do Advento".equals(primary))
            return "O terceiro domingo do Advento convida a reconhecer a alegria da espera. Não é preciso ignorar as dificuldades: um gesto de cuidado já pode ser sinal da esperança que celebramos.";
        if (date.equals(LocalDate.of(2026, 12, 20)) && "Domingo IV do Advento".equals(primary))
            return "Às portas do Natal, o quarto domingo do Advento nos convida a acolher. Podemos preparar espaço para Cristo acolhendo, com tempo e atenção, as pessoas que encontramos.";
        return null;
    }
}
