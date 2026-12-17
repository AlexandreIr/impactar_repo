-- S4-04: anotações do usuário nas aulas. Várias por aula, cada uma ligada ao momento do vídeo.
-- Privadas (D7): nenhuma rota de admin ou instrutor lê esta tabela.
-- Aula ou curso excluído: a anotação fica, com os títulos guardados aqui.
CREATE TABLE lesson_notes (
    id                UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id           UUID          NOT NULL,
    course_id         UUID,                     -- NULL = curso excluído
    lesson_id         UUID,                     -- NULL = aula excluída
    course_title      VARCHAR(200)  NOT NULL,
    module_title      VARCHAR(200)  NOT NULL,
    lesson_title      VARCHAR(200)  NOT NULL,
    position_seconds  INTEGER,                  -- NULL = aula sem vídeo
    content           TEXT          NOT NULL,
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT fk_lesson_notes_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_lesson_notes_course
        FOREIGN KEY (course_id) REFERENCES courses (id) ON DELETE SET NULL,
    CONSTRAINT fk_lesson_notes_lesson
        FOREIGN KEY (lesson_id) REFERENCES lessons (id) ON DELETE SET NULL,
    CONSTRAINT ck_lesson_notes_position CHECK (position_seconds >= 0),
    CONSTRAINT ck_lesson_notes_content CHECK (char_length(content) BETWEEN 1 AND 5000)
);

CREATE INDEX idx_lesson_notes_user_lesson ON lesson_notes (user_id, lesson_id);
CREATE INDEX idx_lesson_notes_lesson      ON lesson_notes (lesson_id);
CREATE INDEX idx_lesson_notes_course      ON lesson_notes (course_id);
