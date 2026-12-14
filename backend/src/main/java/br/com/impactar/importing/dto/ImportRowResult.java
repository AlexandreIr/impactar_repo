package br.com.impactar.importing.dto;

import java.util.Map;

/**
 * Uma linha da pré-visualização.
 *
 * @param line    linha no arquivo (cabeçalho = 1)
 * @param values  valores lidos, por coluna do modelo
 * @param message motivo do erro ou o que vai mudar; null quando não há o que dizer
 */
public record ImportRowResult(int line, ImportStatus status, String message, Map<String, String> values) {
}
