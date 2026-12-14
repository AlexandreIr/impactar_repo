package br.com.impactar.importing;

import br.com.impactar.importing.dto.ImportSummary;
import br.com.impactar.shared.ApiException;

import org.springframework.http.HttpStatus;

final class ImportErrors {

    /** 422: o arquivo chegou, mas tem linhas inválidas. */
    static final HttpStatus UNPROCESSABLE = HttpStatus.valueOf(422);

    private ImportErrors() {
    }

    static void rejectIfAny(ImportSummary summary) {
        if (summary.hasErrors()) {
            throw new ApiException(UNPROCESSABLE, "O arquivo tem " + summary.errors()
                    + " linha(s) com erro. Nada foi gravado. Corrija a planilha e pré-visualize de novo.");
        }
    }
}
