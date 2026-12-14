package br.com.impactar.importing.dto;

import java.util.List;

/** Contagem por situação. Só contagens: nada de e-mail ou ID funcional nos logs. */
public record ImportSummary(int total, int created, int updated, int unchanged, int errors) {

    public static ImportSummary of(List<ImportRowResult> rows) {
        int created = 0;
        int updated = 0;
        int unchanged = 0;
        int errors = 0;
        for (ImportRowResult row : rows) {
            switch (row.status()) {
                case NEW -> created++;
                case UPDATE -> updated++;
                case UNCHANGED -> unchanged++;
                case ERROR -> errors++;
            }
        }
        return new ImportSummary(rows.size(), created, updated, unchanged, errors);
    }

    public boolean hasErrors() {
        return errors > 0;
    }
}
