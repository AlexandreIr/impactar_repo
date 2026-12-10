package br.com.impactar.notification;

import java.util.regex.Pattern;

/** Texto de erro seguro para log e para email_outbox.last_error (sem endereços de e-mail). */
final class EmailErrors {

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");

    private EmailErrors() {
    }

    static String describe(Throwable error) {
        StringBuilder text = new StringBuilder();
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (!text.isEmpty()) {
                text.append(" <- ");
            }
            text.append(current.getClass().getSimpleName());
            if (current.getMessage() != null) {
                text.append(": ").append(current.getMessage());
            }
            if (current.getCause() == current) {
                break;
            }
        }
        return EMAIL.matcher(text).replaceAll("***");
    }
}
