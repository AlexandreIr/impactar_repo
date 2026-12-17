package br.com.impactar.learning.dto;

import java.util.UUID;

import br.com.impactar.learning.ProgressInfo;
import br.com.impactar.learning.ResumePoint;

/** Card "Continuar de onde parou" da home: curso da última aula vista, concluído ou não. */
public record ContinueLearningResponse(
        UUID courseId,
        String courseTitle,
        String thumbnailUrl,
        ResumePoint resume,
        ProgressInfo progress
) {
}
