package br.com.atriocatolico;

import java.time.LocalDate;

/** Referências bibliográficas verificadas. Sem textos do Lecionário e sem dedução por título ou ciclo. */
final class DailyMassReferences {
    private DailyMassReferences() {}
    private static final String ADVENT = "https://www.cnbb.org.br/wp-content/uploads/test-for-pdf/Advento_Cantar_o_Ciclo_do_Natal_diagramado-1.pdf";
    private static final String ASH = "https://www.cnbb.org.br/quarta-feira-de-cinzas-2/";

    static final class Entry {
        final String celebration, first, psalm, second, gospel, source;
        Entry(String celebration, String first, String psalm, String second, String gospel, String source) {
            this.celebration = celebration;
            this.first = first;
            this.psalm = psalm;
            this.second = second;
            this.gospel = gospel;
            this.source = source;
        }
    }

    static Entry lookup(LocalDate date, String primaryCelebration) {
        Entry entry;
        switch (date.toString()) {
            case "2026-02-18":
            case "2027-02-10":
                entry = new Entry("Quarta-feira de Cinzas", "Jl 2,12–18", "Sl 50(51)",
                    "2Cor 5,20–6,2", "Mt 6,1–6.16–18", ASH);
                break;
            case "2026-11-29":
                entry = new Entry("Domingo I do Advento", "Is 63,16b–17; 64,2b–7", "Sl 79(80)",
                    "1Cor 1,3–9", "Mc 13,33–37", ADVENT);
                break;
            case "2026-12-02":
                entry = new Entry("Quarta-feira da Semana I do Advento", "Is 25,6–10a", "Sl 22(23)",
                    null, "Mt 15,29–37", "https://bible.usccb.org/bible/readings/120226.cfm");
                break;
            case "2026-12-06":
                entry = new Entry("Domingo II do Advento", "Is 40,1–5.9–11", "Sl 84(85)",
                    "2Pd 3,8–14", "Mc 1,1–8", ADVENT);
                break;
            case "2026-12-13":
                entry = new Entry("Domingo III do Advento", "Is 61,1–2a.10–11", "Lc 1,46–50.53–54",
                    "1Ts 5,16–24", "Jo 1,6–8.19–28", ADVENT);
                break;
            case "2026-12-20":
                entry = new Entry("Domingo IV do Advento", "2Sm 7,1–5.8b–12.14a.16", "Sl 88(89)",
                    "Rm 16,25–27", "Lc 1,26–38", ADVENT);
                break;
            default:
                return null;
        }
        return entry.celebration.equals(primaryCelebration) ? entry : null;
    }
}
