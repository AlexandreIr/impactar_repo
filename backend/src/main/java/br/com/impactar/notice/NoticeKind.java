package br.com.impactar.notice;

/** Tipo do aviso (coluna notifications.kind). */
public enum NoticeKind {
    /** Trilha atribuída pelo admin (S3-01). */
    TRAIL_ASSIGNED,
    /** Aula nova em curso que o aluno já concluiu (S3-05, D14). */
    LESSON_ADDED
}
