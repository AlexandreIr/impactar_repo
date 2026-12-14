package br.com.impactar.importing;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Leitor de CSV para as importações (S2-02), sem dependências externas.
 *
 * - UTF-8 com ou sem BOM (Excel "CSV UTF-8"). Outra codificação = arquivo rejeitado.
 * - Separador ";" ou "," detectado no cabeçalho (Excel em português usa ";").
 * - Aspas duplas: campos com separador, quebra de linha ou "" (aspas escapadas).
 * - Cabeçalho obrigatório; colunas encontradas pelo nome (ordem livre, sem diferenciar maiúsculas).
 * - Linhas em branco são ignoradas. Limites de tamanho e de linhas.
 */
public final class CsvReader {

    public static final int MAX_BYTES = 2 * 1024 * 1024;
    public static final int MAX_ROWS = 2_000;

    private CsvReader() {
    }

    public static CsvTable read(byte[] data, List<String> expectedColumns) {
        if (data == null || data.length == 0) {
            throw new CsvFormatException("O arquivo está vazio.");
        }
        if (data.length > MAX_BYTES) {
            throw new CsvFormatException("O arquivo passa de 2 MB. Divida a planilha em partes.");
        }

        String content = stripBom(decodeUtf8(data));
        char separator = detectSeparator(content);
        List<ParsedRecord> records = parseRecords(content, separator);

        if (records.isEmpty()) {
            throw new CsvFormatException("O arquivo está vazio.");
        }

        Map<String, Integer> index = headerIndex(records.get(0).values(), expectedColumns);
        List<CsvTable.Row> rows = new ArrayList<>();
        for (int i = 1; i < records.size(); i++) {
            ParsedRecord record = records.get(i);
            if (record.isBlank()) {
                continue;
            }
            if (rows.size() == MAX_ROWS) {
                throw new CsvFormatException("O arquivo passa de " + MAX_ROWS + " linhas. Divida a planilha em partes.");
            }
            Map<String, String> values = new LinkedHashMap<>();
            for (String column : expectedColumns) {
                int position = index.get(column);
                values.put(column, position < record.values().size() ? record.values().get(position).trim() : "");
            }
            rows.add(new CsvTable.Row(record.line(), values));
        }
        if (rows.isEmpty()) {
            throw new CsvFormatException("O arquivo não tem linhas de dados, só o cabeçalho.");
        }
        return new CsvTable(List.copyOf(expectedColumns), List.copyOf(rows));
    }

    /** Planilha modelo: cabeçalho + uma linha de exemplo, com BOM para o Excel abrir acentos corretamente. */
    public static byte[] template(List<String> columns, List<String> example) {
        String text = "﻿" + String.join(";", columns) + "\r\n" + String.join(";", example) + "\r\n";
        return text.getBytes(StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------

    private record ParsedRecord(int line, List<String> values) {

        boolean isBlank() {
            return values.stream().allMatch(String::isBlank);
        }
    }

    private static String decodeUtf8(byte[] data) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(data))
                    .toString();
        } catch (CharacterCodingException e) {
            throw new CsvFormatException(
                    "O arquivo não está em UTF-8. No Excel, use \"Salvar como\" > \"CSV UTF-8 (delimitado por vírgulas)\".");
        }
    }

    private static String stripBom(String content) {
        return content.startsWith("﻿") ? content.substring(1) : content;
    }

    /** Conta ";" e "," fora de aspas na primeira linha; empate ou nenhum = ";". */
    static char detectSeparator(String content) {
        int semicolons = 0;
        int commas = 0;
        boolean quoted = false;
        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (c == '"') {
                quoted = !quoted;
            } else if (!quoted && (c == '\n' || c == '\r')) {
                break;
            } else if (!quoted && c == ';') {
                semicolons++;
            } else if (!quoted && c == ',') {
                commas++;
            }
        }
        return commas > semicolons ? ',' : ';';
    }

    /** RFC 4180 tolerante: CRLF ou LF, aspas duplas, quebra de linha dentro de aspas. */
    private static List<ParsedRecord> parseRecords(String content, char separator) {
        List<ParsedRecord> records = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        int line = 1;
        int recordLine = 1;

        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < content.length() && content.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    if (c == '\n') {
                        line++;
                    }
                    field.append(c);
                }
            } else if (c == '"' && field.toString().isBlank()) {
                field.setLength(0);
                quoted = true;
            } else if (c == separator) {
                fields.add(field.toString());
                field.setLength(0);
            } else if (c == '\r' || c == '\n') {
                if (c == '\r' && i + 1 < content.length() && content.charAt(i + 1) == '\n') {
                    i++;
                }
                fields.add(field.toString());
                field.setLength(0);
                records.add(new ParsedRecord(recordLine, List.copyOf(fields)));
                fields.clear();
                line++;
                recordLine = line;
            } else {
                field.append(c);
            }
        }
        if (quoted) {
            throw new CsvFormatException("Aspas sem fechamento a partir da linha " + recordLine + ".");
        }
        if (field.length() > 0 || !fields.isEmpty()) {
            fields.add(field.toString());
            records.add(new ParsedRecord(recordLine, List.copyOf(fields)));
        }
        return records;
    }

    private static Map<String, Integer> headerIndex(List<String> header, List<String> expectedColumns) {
        Map<String, Integer> found = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            found.putIfAbsent(header.get(i).trim().toLowerCase(Locale.ROOT), i);
        }
        List<String> missing = expectedColumns.stream().filter(column -> !found.containsKey(column)).toList();
        if (!missing.isEmpty()) {
            throw new CsvFormatException("Cabeçalho inválido. Coluna(s) ausente(s): " + String.join(", ", missing)
                    + ". Use o modelo: " + String.join(";", expectedColumns) + ".");
        }
        Map<String, Integer> index = new HashMap<>();
        for (String column : expectedColumns) {
            index.put(column, found.get(column));
        }
        return index;
    }
}
