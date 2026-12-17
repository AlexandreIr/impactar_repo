import { api } from "@/lib/api";
import type { Note } from "@/types/note";

/** Mesmo limite do backend (CreateNoteRequest). */
export const NOTE_MAX_LENGTH = 5000;

export const noteService = {
  /** Todas, por curso e aula. */
  async listAll(): Promise<Note[]> {
    const { data } = await api.get<Note[]>("/learning/notes");
    return data;
  },

  /** Da aula, na ordem do vídeo. */
  async listByLesson(lessonId: string): Promise<Note[]> {
    const { data } = await api.get<Note[]>(`/learning/lessons/${lessonId}/notes`);
    return data;
  },

  async create(lessonId: string, content: string, positionSeconds: number | null): Promise<Note> {
    const { data } = await api.post<Note>(`/learning/lessons/${lessonId}/notes`, { content, positionSeconds });
    return data;
  },

  async update(id: string, content: string): Promise<Note> {
    const { data } = await api.put<Note>(`/learning/notes/${id}`, { content });
    return data;
  },

  async remove(id: string): Promise<void> {
    await api.delete(`/learning/notes/${id}`);
  },
};
