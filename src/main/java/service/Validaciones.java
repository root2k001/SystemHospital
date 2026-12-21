package service;

import configuraciones.PeruTime;

import java.time.Clock;
import java.time.LocalDate;
import java.util.regex.Pattern;

/**
 * Shared field checks for account holders and family patients.
 */
public final class Validaciones {

    public static final Pattern DNI = Pattern.compile("^\\d{8}$");
    public static final Pattern CORREO = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    public static final Pattern TELEFONO = Pattern.compile("^[0-9+()\\-\\s]{7,30}$");

    private Validaciones() {
    }

    public static String requerido(String value, String mensaje) throws BusinessException {
        if (value == null || value.isBlank()) {
            throw new BusinessException(400, mensaje);
        }
        return value.trim();
    }

    public static void maxLength(String value, int max, String mensaje) throws BusinessException {
        if (value != null && value.length() > max) {
            throw new BusinessException(400, mensaje);
        }
    }

    public static String dni(String value) throws BusinessException {
        String dni = requerido(value, "El DNI es obligatorio.");
        if (!DNI.matcher(dni).matches()) {
            throw new BusinessException(400, "El DNI debe contener exactamente 8 dígitos.");
        }
        return dni;
    }

    public static String correoObligatorio(String value) throws BusinessException {
        String correo = requerido(value, "El correo es obligatorio.");
        maxLength(correo, 150, "El correo es demasiado largo.");
        if (!CORREO.matcher(correo).matches()) {
            throw new BusinessException(400, "El correo no es válido.");
        }
        return correo;
    }

    public static String correoOpcional(String value) throws BusinessException {
        if (value == null || value.isBlank()) {
            return "";
        }
        String correo = value.trim();
        maxLength(correo, 150, "El correo es demasiado largo.");
        if (!CORREO.matcher(correo).matches()) {
            throw new BusinessException(400, "El correo no es válido.");
        }
        return correo;
    }

    public static String telefonoOpcional(String value) throws BusinessException {
        if (value == null || value.isBlank()) {
            return "";
        }
        String telefono = value.trim();
        maxLength(telefono, 30, "El teléfono es demasiado largo.");
        if (!TELEFONO.matcher(telefono).matches()) {
            throw new BusinessException(400, "El teléfono no es válido.");
        }
        int digits = 0;
        for (int i = 0; i < telefono.length(); i++) {
            if (Character.isDigit(telefono.charAt(i))) {
                digits++;
            }
        }
        if (digits < 7 || digits > 15) {
            throw new BusinessException(400, "El teléfono no es válido.");
        }
        return telefono;
    }

    public static String fechaNacimientoOpcional(String value, Clock clock) throws BusinessException {
        if (value == null || value.isBlank()) {
            return "";
        }
        LocalDate fecha = PeruTime.parseFecha(value.trim());
        if (fecha == null) {
            throw new BusinessException(400, "La fecha de nacimiento no es válida.");
        }
        if (fecha.isAfter(PeruTime.now(clock).toLocalDate())) {
            throw new BusinessException(400, "La fecha de nacimiento no puede ser futura.");
        }
        return fecha.toString();
    }
}
