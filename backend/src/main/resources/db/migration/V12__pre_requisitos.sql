-- =====================================================================
-- V12 · Pré-requisitos entre cursos (S3-05)
-- course_id exige required_course_id. Ciclos são recusados pelo PrerequisiteService.
-- Curso exigido que for despublicado deixa de ser cobrado; excluído, a linha some.
-- =====================================================================

CREATE TABLE course_prerequisites (
    course_id           UUID NOT NULL,
    required_course_id  UUID NOT NULL,

    CONSTRAINT pk_course_prerequisites PRIMARY KEY (course_id, required_course_id),
    CONSTRAINT fk_course_prerequisites_course
        FOREIGN KEY (course_id) REFERENCES courses (id) ON DELETE CASCADE,
    CONSTRAINT fk_course_prerequisites_required
        FOREIGN KEY (required_course_id) REFERENCES courses (id) ON DELETE CASCADE,
    CONSTRAINT ck_course_prerequisites_self CHECK (course_id <> required_course_id)
);

CREATE INDEX idx_course_prerequisites_required ON course_prerequisites (required_course_id);
