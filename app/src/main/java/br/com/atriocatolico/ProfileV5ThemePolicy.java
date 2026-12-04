package br.com.atriocatolico;

/** UI policy: consumes the project's calendar; never computes or stores a second date. */
final class ProfileV5ThemePolicy {
    enum Motif {
        ADVENT("advento", 0xFF282034, 0xFF3D2B4A, "Tempo de espera e esperança."),
        CHRISTMAS("natal", 0xFF30251C, 0xFF4B3720, "Uma luz nasceu. Celebremos a alegria."),
        ORDINARY("comum", 0xFF172E25, 0xFF244637, "A fé cresce no dia a dia."),
        LENT("quaresma", 0xFF2D2128, 0xFF47313D, "Tempo de oração e conversão."),
        TRIDUUM("triduo", 0xFF301F23, 0xFF4F2932, "Com Cristo, da cruz à vida."),
        EASTER("pascal", 0xFF29271D, 0xFF493E24, "Cristo ressuscitou. A vida venceu."),
        ATRIO("institucional", 0xFF321D27, 0xFF522B3A, "Um lugar de encontro e acolhimento.");

        final String resourceName;
        final int surface, light;
        final String message;

        Motif(String suffix, int surface, int light, String message) {
            this.resourceName = "perfil_v5_vitral_" + suffix;
            this.surface = surface;
            this.light = light;
            this.message = message;
        }
    }

    private ProfileV5ThemePolicy() {}

    static boolean enabled(String build, boolean debug, boolean optIn, boolean pilot,
                           boolean remote, boolean push) {
        return enabled(build, debug, optIn, pilot, remote, push, false);
    }

    static boolean enabled(String build, boolean debug, boolean optIn, boolean pilot,
                           boolean remote, boolean push, boolean functionalQa64) {
        boolean localLab = pilot && !remote && !functionalQa64;
        boolean physicalQa = functionalQa64 && remote && !pilot;
        return "qaGeral".equals(build) && debug && optIn && !push && (localLab || physicalQa);
    }

    static Motif resolve(LiturgicalCalendarBR.Day day) {
        // A red celebration can change the accent, but not the name or motif of its season.
        switch (day.season) {
            case ADVENT: return Motif.ADVENT;
            case CHRISTMAS: return Motif.CHRISTMAS;
            case ORDINARY: return Motif.ORDINARY;
            case LENT: return Motif.LENT;
            case TRIDUUM: return Motif.TRIDUUM;
            case EASTER: return Motif.EASTER;
            case ATRIO: return Motif.ATRIO;
            default: throw new IllegalArgumentException("Temporada sem vitral");
        }
    }
}
