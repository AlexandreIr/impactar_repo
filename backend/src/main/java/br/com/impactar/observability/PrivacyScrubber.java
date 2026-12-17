package br.com.impactar.observability;

import java.util.regex.Pattern;

/** Remove dados pessoais e segredos de textos que saem da aplicação (Sentry). */
public final class PrivacyScrubber {

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");
    /** token=... (link de redefinição de senha) e similares em URLs e mensagens. */
    private static final Pattern SECRET_PARAM =
            Pattern.compile("(?i)((?:token|password|senha|code)=)[^&\\s\"']+");
    /** JWT (três blocos base64url separados por ponto). */
    private static final Pattern JWT = Pattern.compile("eyJ[\\w-]+\\.[\\w-]+\\.[\\w-]+");

    /** Token do convite no caminho: /convite/{token} e /public/invites/{token}. */
    private static final Pattern INVITE_PATH = Pattern.compile("(/(?:convite|invites)/)[\\w-]{20,}");

    private PrivacyScrubber() {
    }

    public static String scrub(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String result = EMAIL.matcher(text).replaceAll("[email]");
        result = JWT.matcher(result).replaceAll("[jwt]");
        result = INVITE_PATH.matcher(result).replaceAll("$1[Filtered]");
        return SECRET_PARAM.matcher(result).replaceAll("$1[Filtered]");
    }
}
