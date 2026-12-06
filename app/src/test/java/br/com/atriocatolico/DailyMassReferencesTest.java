package br.com.atriocatolico;

import java.time.LocalDate;
import org.junit.Test;
import static org.junit.Assert.*;

public class DailyMassReferencesTest {
    @Test public void adventSundayUsesCycleBReferencesAndFourSections() {
        var day = DailyMassReferences.lookup(LocalDate.of(2026, 12, 6), "Domingo II do Advento");
        assertNotNull(day);
        assertEquals("Is 40,1–5.9–11", day.first);
        assertEquals("Sl 84(85)", day.psalm);
        assertEquals("2Pd 3,8–14", day.second);
        assertEquals("Mc 1,1–8", day.gospel);
    }

    @Test public void weekdayDoesNotInventSecondReading() {
        var day = DailyMassReferences.lookup(LocalDate.of(2026, 12, 2), "Quarta-feira da Semana I do Advento");
        assertNotNull(day);
        assertNull(day.second);
    }

    @Test public void ashesMoveButNeverGetAppliedToAnotherCelebrationOrYear() {
        var d2026 = LocalDate.of(2026, 2, 18);
        var d2027 = LocalDate.of(2027, 2, 10);
        assertEquals("Jl 2,12–18", DailyMassReferences.lookup(d2026, "Quarta-feira de Cinzas").first);
        assertEquals("Jl 2,12–18", DailyMassReferences.lookup(d2027, "Quarta-feira de Cinzas").first);
        assertNull(DailyMassReferences.lookup(d2027, "Santa Escolástica"));
        assertNull(DailyMassReferences.lookup(d2027, null));
        assertNull(DailyMassReferences.lookup(d2027.plusDays(1), "Quarta-feira de Cinzas"));
        assertNull(DailyMassReferences.lookup(LocalDate.of(2028, 2, 29), "Quarta-feira de Cinzas"));
    }
}
