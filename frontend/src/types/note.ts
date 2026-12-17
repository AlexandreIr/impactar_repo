/** Anotação privada do usuário, ligada a uma aula. */
export interface Note {
  id: string;
  /** null = curso excluído. */
  courseId: string | null;
  courseTitle: string;
  moduleTitle: string;
  /** null = aula excluída: sem link, só o título. */
  lessonId: string | null;
  lessonTitle: string;
  /** Segundo do vídeo em que foi feita; null = aula sem vídeo. */
  positionSeconds: number | null;
  content: string;
  createdAt: string;
  updatedAt: string;
}
