package br.com.impactar.importing.dto;

/** Situação de cada linha na pré-visualização. */
public enum ImportStatus {
    /** Será criado. */
    NEW,
    /** Já existe e será alterado (usuários: escola e/ou ID funcional, D4). */
    UPDATE,
    /** Já existe e nada muda (reimportação da mesma planilha). */
    UNCHANGED,
    /** Linha com problema: nada do arquivo é gravado enquanto houver erro. */
    ERROR
}
