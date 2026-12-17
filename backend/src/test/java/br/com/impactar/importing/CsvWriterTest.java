package br.com.impactar.importing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class CsvWriterTest {

    private static String write(List<String> values) throws IOException {
        StringWriter out = new StringWriter();
        new CsvWriter(out, List.of("nome", "escola")).row(values);
        return out.toString();
    }

    @Test
    void startsWithBomAndUsesSemicolonAndCrlf() throws IOException {
        assertEquals("\uFEFFnome;escola\r\nJoão;EE São José\r\n", write(List.of("João", "EE São José")));
    }

    @Test
    void nullsBecomeEmptyAndSpecialCharactersAreQuoted() throws IOException {
        assertEquals("\uFEFFnome;escola\r\n;\"EE \"\"A\"\"; anexo\"\r\n", write(Arrays.asList(null, "EE \"A\"; anexo")));
    }

    @Test
    void formulasAreNeutralized() {
        assertEquals("'=1+1", CsvWriter.escape("=1+1"));
        assertEquals("'+55", CsvWriter.escape("+55"));
        assertEquals("'-1", CsvWriter.escape("-1"));
        assertEquals("'@SUM(A1)", CsvWriter.escape("@SUM(A1)"));
        assertEquals("\"'=HYPERLINK(\"\"http://x\"\";1)\"", CsvWriter.escape("=HYPERLINK(\"http://x\";1)"));
    }

    @Test
    void readerUnderstandsWhatTheWriterProduces() throws IOException {
        String csv = write(List.of("Ana \"Aninha\"", "EE A; B"));

        CsvTable table = CsvReader.read(csv.getBytes(StandardCharsets.UTF_8), List.of("nome", "escola"));

        assertEquals("Ana \"Aninha\"", table.rows().getFirst().values().get("nome"));
        assertEquals("EE A; B", table.rows().getFirst().values().get("escola"));
    }
}
