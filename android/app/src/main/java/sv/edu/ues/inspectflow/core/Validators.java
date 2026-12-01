package sv.edu.ues.inspectflow.core;

import java.util.regex.Pattern;

/** Validaciones de formularios (mismas reglas que la API). */
public final class Validators {

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    public static final int MIN_PASSWORD = 8;
    public static final int MAX_PASSWORD = 72;

    private Validators() {
    }

    public static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public static boolean isEmail(String value) {
        return value != null && EMAIL.matcher(value.trim()).matches();
    }

    public static boolean isValidPassword(String value) {
        return value != null && value.length() >= MIN_PASSWORD && value.length() <= MAX_PASSWORD;
    }

    public static boolean isHexColor(String value) {
        return value != null && value.matches("^#[0-9A-Fa-f]{6}$");
    }
}
