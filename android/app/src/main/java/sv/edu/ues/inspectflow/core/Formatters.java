package sv.edu.ues.inspectflow.core;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.Locale;

/** Formatos de fecha en español, consistentes con los mockups. */
public final class Formatters {

    private static final Locale ES = Locale.forLanguageTag("es-SV");
    private static final String[] MONTHS_SHORT = {"Ene", "Feb", "Mar", "Abr", "May", "Jun",
            "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"};

    private Formatters() {
    }

    private static LocalDateTime toLocal(long millis) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault());
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(ES) + s.substring(1);
    }

    /** "Jueves, 15 de Octubre de 2026" */
    public static String longDate(long millis) {
        LocalDateTime d = toLocal(millis);
        String day = capitalize(d.getDayOfWeek().getDisplayName(TextStyle.FULL, ES));
        String month = capitalize(d.getMonth().getDisplayName(TextStyle.FULL, ES));
        return day + ", " + d.getDayOfMonth() + " de " + month + " de " + d.getYear();
    }

    /** "14 Oct, 2026" */
    public static String shortDate(long millis) {
        LocalDateTime d = toLocal(millis);
        return d.getDayOfMonth() + " " + MONTHS_SHORT[d.getMonthValue() - 1] + ", " + d.getYear();
    }

    /** "10:00 AM" */
    public static String time(long millis) {
        LocalDateTime d = toLocal(millis);
        int h = d.getHour();
        String suffix = h < 12 ? "AM" : "PM";
        int h12 = h % 12 == 0 ? 12 : h % 12;
        return String.format(Locale.US, "%d:%02d %s", h12, d.getMinute(), suffix);
    }

    /** "15 Oct 2026, 10:00 AM" */
    public static String dateTime(long millis) {
        LocalDateTime d = toLocal(millis);
        return d.getDayOfMonth() + " " + MONTHS_SHORT[d.getMonthValue() - 1] + " " + d.getYear() + ", " + time(millis);
    }

    /** "Hoy, 14:32" / "Ayer, 16:40" / "12 Oct, 14:00" */
    public static String relativeDay(long millis) {
        LocalDateTime d = toLocal(millis);
        LocalDate today = LocalDate.now();
        String hm = String.format(Locale.US, "%02d:%02d", d.getHour(), d.getMinute());
        if (d.toLocalDate().equals(today)) {
            return "Hoy, " + hm;
        }
        if (d.toLocalDate().equals(today.minusDays(1))) {
            return "Ayer, " + hm;
        }
        return d.getDayOfMonth() + " " + MONTHS_SHORT[d.getMonthValue() - 1] + ", " + hm;
    }

    /** "Hoy, 10:00" para próximas inspecciones o fecha corta si no es hoy. */
    public static String schedule(long millis) {
        LocalDateTime d = toLocal(millis);
        LocalDate today = LocalDate.now();
        String hm = String.format(Locale.US, "%02d:%02d", d.getHour(), d.getMinute());
        if (d.toLocalDate().equals(today)) {
            return "Hoy, " + hm;
        }
        if (d.toLocalDate().equals(today.plusDays(1))) {
            return "Mañana, " + hm;
        }
        return shortDate(millis);
    }

    /** "Hace 10 min", "Hace 1 hora", "Hace 3 días" */
    public static String ago(long millis) {
        long diff = Math.max(0, System.currentTimeMillis() - millis) / 1000;
        if (diff < 60) {
            return "Hace un momento";
        }
        long min = diff / 60;
        if (min < 60) {
            return "Hace " + min + " min";
        }
        long hours = min / 60;
        if (hours < 24) {
            return hours == 1 ? "Hace 1 hora" : "Hace " + hours + " horas";
        }
        long days = hours / 24;
        return days == 1 ? "Hace 1 día" : "Hace " + days + " días";
    }

    /** Iniciales para el avatar: "Pablo Martínez" -> "PM" */
    public static String initials(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "?";
        }
        String[] parts = fullName.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        sb.append(Character.toUpperCase(parts[0].charAt(0)));
        if (parts.length > 1) {
            sb.append(Character.toUpperCase(parts[1].charAt(0)));
        }
        return sb.toString();
    }

    /** Primer nombre: "Pablo Martínez" -> "Pablo" */
    public static String firstName(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "";
        }
        return fullName.trim().split("\\s+")[0];
    }
}
