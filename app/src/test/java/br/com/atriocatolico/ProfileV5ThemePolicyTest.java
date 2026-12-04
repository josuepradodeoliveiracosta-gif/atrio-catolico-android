package br.com.atriocatolico;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProfileV5ThemePolicyTest {
    private static LiturgicalCalendarBR.Day day(String date) {
        return LiturgicalCalendarBR.day(LocalDate.parse(date));
    }

    @Test public void opensOnlyInTheLocalQaOptIn() {
        assertTrue(ProfileV5ThemePolicy.enabled("qaGeral", true, true, true, false, false));
        assertFalse(ProfileV5ThemePolicy.enabled("qaGeral", true, false, true, false, false));
        assertFalse(ProfileV5ThemePolicy.enabled("qaGeral", true, true, true, true, false));
        assertFalse(ProfileV5ThemePolicy.enabled("qaGeral", true, true, true, false, true));
        assertFalse(ProfileV5ThemePolicy.enabled("qaGeral", true, true, false, false, false));
        assertFalse(ProfileV5ThemePolicy.enabled("qaGeral", false, true, true, false, false));
        for (String build : new String[]{"release", "debug", "perfilQa", "chatQa", "otaPilot"}) {
            assertFalse(ProfileV5ThemePolicy.enabled(build, true, true, true, false, false));
        }
    }

    @Test public void physicalQaRequiresExplicitRound64AndRemainsClosedInOtherModes() {
        assertTrue(ProfileV5ThemePolicy.enabled("qaGeral", true, true, false, true, false, true));
        assertFalse(ProfileV5ThemePolicy.enabled("qaGeral", true, true, false, true, false, false));
        assertFalse(ProfileV5ThemePolicy.enabled("qaGeral", true, true, true, true, false, true));
        assertFalse(ProfileV5ThemePolicy.enabled("qaGeral", true, true, false, false, false, true));
        assertFalse(ProfileV5ThemePolicy.enabled("qaGeral", true, true, false, true, true, true));
        assertFalse(ProfileV5ThemePolicy.enabled("qaGeral", true, false, false, true, false, true));
        assertFalse(ProfileV5ThemePolicy.enabled("qaGeral", false, true, false, true, false, true));
        for (String build : new String[]{"release", "debug", "perfilQa", "chatQa", "otaPilot"}) {
            assertFalse(ProfileV5ThemePolicy.enabled(build, true, true, false, true, false, true));
        }
    }

    @Test public void hasExactlySevenResourcesWithContrastForEveryTitle() {
        String[] names = {"advento", "natal", "comum", "quaresma", "triduo", "pascal", "institucional"};
        ProfileV5ThemePolicy.Motif[] motives = ProfileV5ThemePolicy.Motif.values();
        Set<String> unique = new HashSet<>();
        for (int i = 0; i < motives.length; i++) {
            var motif = motives[i];
            var season = LiturgicalCalendarBR.Season.valueOf(motif.name());
            assertSame(motif, ProfileV5ThemePolicy.resolve(new LiturgicalCalendarBR.Day(season, "", false, 0)));
            assertEquals("perfil_v5_vitral_" + names[i], motif.resourceName);
            assertTrue(unique.add(motif.resourceName));
            assertTrue(contrast(0xFFF3E7DD, motif.surface) >= 4.5);
            assertTrue(contrast(0xFFF3E7DD, motif.light) >= 4.5);
        }
        assertEquals(7, unique.size());
    }

    @Test public void followsTheExistingLocalMidnightAndKeepsTheMotifOnRedFeasts() {
        var before = ZonedDateTime.parse("2027-03-27T23:59:59-03:00[America/Fortaleza]");
        var boundary = LiturgicalCalendarBR.nextChange(before);
        assertEquals(before.plusSeconds(1), boundary);
        assertSame(ProfileV5ThemePolicy.Motif.TRIDUUM,
            ProfileV5ThemePolicy.resolve(LiturgicalCalendarBR.day(before.toLocalDate())));
        assertSame(ProfileV5ThemePolicy.Motif.EASTER,
            ProfileV5ThemePolicy.resolve(LiturgicalCalendarBR.day(boundary.toLocalDate())));
        assertTrue(day("2027-03-21").red);
        assertSame(ProfileV5ThemePolicy.Motif.LENT, ProfileV5ThemePolicy.resolve(day("2027-03-21")));
        assertTrue(day("2027-05-16").red);
        assertSame(ProfileV5ThemePolicy.Motif.EASTER, ProfileV5ThemePolicy.resolve(day("2027-05-16")));
    }

    private static double contrast(int lighter, int darker) {
        return (luminance(lighter) + 0.05) / (luminance(darker) + 0.05);
    }

    private static double luminance(int argb) {
        return 0.2126 * channel(argb, 16) + 0.7152 * channel(argb, 8) + 0.0722 * channel(argb, 0);
    }

    private static double channel(int argb, int shift) {
        double n = ((argb >>> shift) & 255) / 255.0;
        return n <= 0.04045 ? n / 12.92 : Math.pow((n + 0.055) / 1.055, 2.4);
    }
}
