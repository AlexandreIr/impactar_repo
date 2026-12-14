package br.com.impactar.importing;

import java.util.List;
import java.util.Map;

/**
 * Arquivo CSV lido: colunas esperadas e as linhas de dados.
 *
 * @param rows linhas de dados, sem o cabeçalho e sem linhas em branco
 */
public record CsvTable(List<String> columns, List<Row> rows) {

    /**
     * @param line   número da linha no arquivo (o cabeçalho é a linha 1), para o admin achar no Excel
     * @param values valor de cada coluna esperada (nunca null; ausente = "")
     */
    public record Row(int line, Map<String, String> values) {

        public String get(String column) {
            return values.getOrDefault(column, "");
        }
    }
}
