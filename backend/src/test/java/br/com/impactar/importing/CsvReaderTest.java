package br.com.impactar.importing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

class CsvReaderTest {

    private static final List<String> COLUMNS = List.of("diretoria", "escola");

    private static CsvTable read(String content) {
        return CsvReader.read(content.getBytes(StandardCharsets.UTF_8), COLUMNS);
    }

    @Test
    void readsExcelFileWithBomSemicolonAndCrlf() {
        CsvTable table = read("﻿diretoria;escola\r\nNorte 1;EE João\r\nNorte 1;EE Maria\r\n");

        assertEquals(2, table.rows().size());
        assertEquals("Norte 1", table.rows().get(0).get("diretoria"));
        assertEquals("EE João", table.rows().get(0).get("escola"));
        assertEquals(2, table.rows().get(0).line());
        assertEquals(3, table.rows().get(1).line());
    }

    @Test
    void detectsCommaSeparator() {
        CsvTable table = read("diretoria,escola\nSul,EE Ana\n");

        assertEquals("Sul", table.rows().get(0).get("diretoria"));
        assertEquals("EE Ana", table.rows().get(0).get("escola"));
    }

    @Test
    void handlesQuotesEscapedQuotesAndLineBreaks() {
        CsvTable table = read("diretoria;escola\n\"Norte; Leste\";\"EE \"\"Dom\"\"\nPedro\"\nSul;EE B\n");

        assertEquals("Norte; Leste", table.rows().get(0).get("diretoria"));
        assertEquals("EE \"Dom\"\nPedro", table.rows().get(0).get("escola"));
        assertEquals(4, table.rows().get(1).line(), "a quebra dentro das aspas conta como linha do arquivo");
    }

    @Test
    void headerIsCaseInsensitiveAndOrderFree() {
        CsvTable table = read("ESCOLA; Diretoria ;extra\nEE A;Norte;x\n");

        assertEquals("Norte", table.rows().get(0).get("diretoria"));
        assertEquals("EE A", table.rows().get(0).get("escola"));
    }

    @Test
    void missingColumnsBecomeEmptyAndBlankLinesAreSkipped() {
        CsvTable table = read("diretoria;escola\nNorte\n;\n\nSul;EE B");

        assertEquals(2, table.rows().size());
        assertEquals("", table.rows().get(0).get("escola"));
        assertEquals(5, table.rows().get(1).line());
    }

    @Test
    void keepsLastLineWithoutNewlineOrSeparator() {
        CsvTable table = read("diretoria;escola\nSul;EE B\nNorte");

        assertEquals(2, table.rows().size());
        assertEquals("Norte", table.rows().get(1).get("diretoria"));
        assertEquals("", table.rows().get(1).get("escola"));
    }

    @Test
    void rejectsMissingHeaderColumn() {
        CsvFormatException ex = assertThrows(CsvFormatException.class, () -> read("diretoria;nome\nA;B\n"));
        assertTrue(ex.getMessage().contains("escola"));
    }

    @Test
    void rejectsNonUtf8File() {
        byte[] latin1 = "diretoria;escola\nNorte;EE João\n".getBytes(Charset.forName("windows-1252"));

        CsvFormatException ex = assertThrows(CsvFormatException.class, () -> CsvReader.read(latin1, COLUMNS));
        assertTrue(ex.getMessage().contains("UTF-8"));
    }

    @Test
    void rejectsEmptyHeaderOnlyAndUnclosedQuotes() {
        assertThrows(CsvFormatException.class, () -> CsvReader.read(new byte[0], COLUMNS));
        assertThrows(CsvFormatException.class, () -> read("diretoria;escola\n"));
        assertThrows(CsvFormatException.class, () -> read("diretoria;escola\n\"Norte;EE A\n"));
    }

    @Test
    void enforcesRowAndSizeLimits() {
        StringBuilder content = new StringBuilder("diretoria;escola\n");
        for (int i = 0; i <= CsvReader.MAX_ROWS; i++) {
            content.append("D;E").append(i).append('\n');
        }
        assertThrows(CsvFormatException.class, () -> read(content.toString()));
        assertThrows(CsvFormatException.class, () -> CsvReader.read(new byte[CsvReader.MAX_BYTES + 1], COLUMNS));
    }

    @Test
    void acceptsExactlyMaxRows() {
        StringBuilder content = new StringBuilder("diretoria;escola\n");
        for (int i = 0; i < CsvReader.MAX_ROWS; i++) {
            content.append("D;E").append(i).append('\n');
        }
        assertEquals(CsvReader.MAX_ROWS, read(content.toString()).rows().size());
    }

    @Test
    void templateHasBomHeaderAndExample() {
        String template = new String(CsvReader.template(COLUMNS, List.of("Norte", "EE A")), StandardCharsets.UTF_8);

        assertEquals("﻿diretoria;escola\r\nNorte;EE A\r\n", template);
        assertEquals(1, CsvReader.read(CsvReader.template(COLUMNS, List.of("Norte", "EE A")), COLUMNS).rows().size());
    }
}
