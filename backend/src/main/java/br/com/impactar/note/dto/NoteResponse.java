package br.com.impactar.note.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Títulos atuais; se a aula ou o curso foi excluído, os guardados na anotação.
 * lessonId null = aula excluída (sem link). positionSeconds null = aula sem vídeo.
 */
public record NoteResponse(
        UUID id,
        UUID courseId,
        String courseTitle,
        String moduleTitle,
        UUID lessonId,
        String lessonTitle,
        Integer positionSeconds,
        String content,
        Instant createdAt,
        Instant updatedAt
) {
}
