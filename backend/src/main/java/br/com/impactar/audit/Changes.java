package br.com.impactar.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Campos que mudaram numa edição: "Alterou: título, vídeo". Só os nomes dos campos, para não copiar
 * dados pessoais nem textos longos; o valor só entra quando quem chama informa (perfil e situação).
 * Monte antes de alterar a entidade.
 */
public final class Changes {

    private final List<String> fields = new ArrayList<>();

    public Changes add(String field, Object before, Object after) {
        if (!Objects.equals(before, after)) {
            fields.add(field);
        }
        return this;
    }

    /** "perfil (Aluno → Instrutor)". */
    public Changes addWithValues(String field, String before, String after) {
        if (!Objects.equals(before, after)) {
            fields.add(field + " (" + before + " → " + after + ")");
        }
        return this;
    }

    /** Salvou sem mudar nada: não há o que registrar. */
    public boolean isEmpty() {
        return fields.isEmpty();
    }

    @Override
    public String toString() {
        return "Alterou: " + String.join(", ", fields);
    }
}
