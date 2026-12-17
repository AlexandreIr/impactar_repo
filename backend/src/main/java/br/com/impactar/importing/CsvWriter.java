package br.com.impactar.importing;

import java.io.IOException;
import java.io.Writer;
import java.util.List;

/** Grava CSV no formato que o Excel em português abre direto: UTF-8 com BOM, ";" e CRLF (D5). */
public final class CsvWriter {

    private static final char BOM = '\uFEFF';

    private final Writer out;

    /** Já grava o BOM e o cabeçalho. O writer precisa ser UTF-8. */
    public CsvWriter(Writer out, List<String> columns) throws IOException {
        this.out = out;
        out.write(BOM);
        row(columns);
    }

    public void row(List<String> values) throws IOException {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                out.write(';');
            }
            out.write(escape(values.get(i)));
        }
        out.write("\r\n");
    }

    /**
     * Texto que começa com =, +, -, @, tab ou CR seria executado como fórmula pelo Excel. O nome vem do
     * cadastro por convite, que é público: o apóstrofo faz a planilha tratar como texto.
     */
    static String escape(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String safe = "=+-@\t\r".indexOf(value.charAt(0)) >= 0 ? "'" + value : value;
        boolean quoted = safe.chars().anyMatch(c -> c == ';' || c == '"' || c == '\n' || c == '\r');
        return quoted ? '"' + safe.replace("\"", "\"\"") + '"' : safe;
    }
}
