-- S4-03: avaliação opcional do curso (múltipla escolha, uma alternativa certa, tentativas ilimitadas).
-- Ativa = o aluno precisa ser aprovado para concluir o curso e receber o certificado.
CREATE TABLE quizzes (
    course_id      UUID         PRIMARY KEY,
    active         BOOLEAN      NOT NULL DEFAULT FALSE,
    passing_score  INTEGER      NOT NULL DEFAULT 70,      -- nota mínima, em %
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT fk_quizzes_course
        FOREIGN KEY (course_id) REFERENCES courses (id) ON DELETE CASCADE,
    CONSTRAINT ck_quizzes_passing_score CHECK (passing_score BETWEEN 1 AND 100)
);

CREATE TABLE quiz_questions (
    id           UUID     PRIMARY KEY DEFAULT gen_random_uuid(),
    course_id    UUID     NOT NULL,
    statement    TEXT     NOT NULL,
    order_index  INTEGER  NOT NULL,

    CONSTRAINT fk_quiz_questions_quiz
        FOREIGN KEY (course_id) REFERENCES quizzes (course_id) ON DELETE CASCADE
);

CREATE INDEX idx_quiz_questions_course ON quiz_questions (course_id, order_index);

CREATE TABLE quiz_options (
    id           UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id  UUID           NOT NULL,
    text         VARCHAR(1000)  NOT NULL,
    correct      BOOLEAN        NOT NULL,
    order_index  INTEGER        NOT NULL,

    CONSTRAINT fk_quiz_options_question
        FOREIGN KEY (question_id) REFERENCES quiz_questions (id) ON DELETE CASCADE
);

CREATE INDEX idx_quiz_options_question ON quiz_options (question_id, order_index);
CREATE UNIQUE INDEX uq_quiz_options_correct ON quiz_options (question_id) WHERE correct;

-- Nota mínima da época: mudar a avaliação depois não reprova quem já passou.
CREATE TABLE quiz_attempts (
    id               UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID         NOT NULL,
    course_id        UUID         NOT NULL,
    correct_answers  INTEGER      NOT NULL,
    total_questions  INTEGER      NOT NULL,
    score            INTEGER      NOT NULL,
    passing_score    INTEGER      NOT NULL,
    passed           BOOLEAN      NOT NULL,
    submitted_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT fk_quiz_attempts_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_quiz_attempts_course
        FOREIGN KEY (course_id) REFERENCES courses (id) ON DELETE CASCADE
);

CREATE INDEX idx_quiz_attempts_user_course ON quiz_attempts (user_id, course_id);
CREATE INDEX idx_quiz_attempts_course      ON quiz_attempts (course_id);

-- Regra única de "falta a avaliação", usada por certificados, pré-requisitos, atribuições e painel.
-- Quem já tem o certificado do curso nunca fica pendente.
CREATE FUNCTION quiz_pending(p_user_id UUID, p_course_id UUID) RETURNS BOOLEAN
    LANGUAGE sql STABLE
AS $$
    SELECT EXISTS (SELECT 1 FROM quizzes q WHERE q.course_id = p_course_id AND q.active)
       AND NOT EXISTS (SELECT 1 FROM quiz_attempts a
                        WHERE a.user_id = p_user_id AND a.course_id = p_course_id AND a.passed)
       AND NOT EXISTS (SELECT 1 FROM certificates c
                        WHERE c.user_id = p_user_id AND c.course_id = p_course_id)
$$;
