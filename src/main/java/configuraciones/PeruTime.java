package configuraciones;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/**
 * Clinic clock: America/Lima (UTC-5, no DST).
 */
public final class PeruTime {

    public static final ZoneId ZONE = ZoneId.of("America/Lima");
    public static final DateTimeFormatter FECHA = DateTimeFormatter.ISO_LOCAL_DATE;
    public static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm")
            .withResolverStyle(ResolverStyle.STRICT);

    private PeruTime() {
    }

    public static ZonedDateTime now() {
        return now(Clock.system(ZONE));
    }

    public static ZonedDateTime now(Clock clock) {
        return ZonedDateTime.now(clock).withZoneSameInstant(ZONE);
    }

    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }

    public static LocalDate parseFecha(String fecha) {
        if (fecha == null) {
            return null;
        }
        try {
            return LocalDate.parse(fecha.trim(), FECHA);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public static LocalTime parseHora(String hora) {
        if (hora == null) {
            return null;
        }
        try {
            return LocalTime.parse(hora.trim(), HORA);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public static ZonedDateTime at(LocalDate fecha, LocalTime hora) {
        return LocalDateTime.of(fecha, hora).atZone(ZONE);
    }

    public static String diaSemana(LocalDate fecha) {
        DayOfWeek day = fecha.getDayOfWeek();
        return switch (day) {
            case MONDAY -> "Lunes";
            case TUESDAY -> "Martes";
            case WEDNESDAY -> "Miércoles";
            case THURSDAY -> "Jueves";
            case FRIDAY -> "Viernes";
            case SATURDAY -> "Sábado";
            case SUNDAY -> "Domingo";
        };
    }
}
