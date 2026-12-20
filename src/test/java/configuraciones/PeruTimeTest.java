package configuraciones;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PeruTimeTest {

    @Test
    void despuesDeLas19EnLimaUtcYaEsElDiaSiguiente() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-21T01:30:00Z"), ZoneOffset.UTC);
        ZonedDateTime lima = PeruTime.now(clock);

        assertEquals(LocalDate.of(2026, 12, 20), lima.toLocalDate());
        assertEquals(20, lima.getHour());
        assertEquals(30, lima.getMinute());
        assertEquals(PeruTime.ZONE, lima.getZone());
        assertEquals(LocalDate.of(2026, 12, 21), clock.instant().atZone(ZoneOffset.UTC).toLocalDate());
    }

    @Test
    void citaDeLas21DelMismoDiaSigueSiendoFuturaDespuesDeLas19() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-21T01:30:00Z"), ZoneOffset.UTC);
        ZonedDateTime cita = PeruTime.at(LocalDate.of(2026, 12, 20), LocalTime.of(21, 0));
        assertTrue(cita.isAfter(PeruTime.now(clock)));
    }

    @Test
    void parseaFechaYHoraEstrictas() {
        assertEquals(LocalDate.of(2026, 12, 22), PeruTime.parseFecha("2026-12-22"));
        assertEquals(LocalTime.of(8, 0), PeruTime.parseHora("08:00"));
        assertNull(PeruTime.parseFecha("22/12/2026"));
        assertNull(PeruTime.parseHora("8:00"));
        assertNull(PeruTime.parseHora("24:00"));
    }

    @Test
    void diaSemanaEnEspanol() {
        assertEquals("Martes", PeruTime.diaSemana(LocalDate.of(2026, 12, 22)));
        assertEquals("Domingo", PeruTime.diaSemana(LocalDate.of(2026, 12, 20)));
    }

    @Test
    void noUsaLaFechaUtcComoFechaDeLaClinica() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-21T00:00:00Z"), ZoneOffset.UTC);
        ZonedDateTime lima = PeruTime.now(clock);
        assertEquals(LocalDate.of(2026, 12, 20), lima.toLocalDate());
        assertFalse(lima.toLocalDate().equals(LocalDate.of(2026, 12, 21)));
    }
}
