package br.com.impactar.importing;

import java.util.Locale;

/** Normalização de nomes vindos da planilha. */
public final class Names {

    private Names() {
    }

    /** Remove espaços nas pontas e espaços repetidos (inclui o espaço não separável do Excel). */
    public static String clean(String value) {
        if (value == null) {
            return "";
        }
        return value.replace(' ', ' ').trim().replaceAll("\\s+", " ");
    }

    /** Chave de comparação: limpa e em minúsculas (igual ao índice lower(name) do banco). */
    public static String key(String value) {
        return clean(value).toLowerCase(Locale.ROOT);
    }

    /** Chave de uma escola: o mesmo nome pode existir em diretorias diferentes. */
    public static String schoolKey(String directorate, String school) {
        return key(directorate) + "\u0000" + key(school);
    }
}
