package br.com.impactar.importing.dto;

import java.util.List;

/** Resultado da pré-visualização: nada foi gravado. */
public record ImportPreview(List<String> columns, List<ImportRowResult> rows, ImportSummary summary) {
}
