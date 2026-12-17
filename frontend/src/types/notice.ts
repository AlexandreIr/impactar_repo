export type NoticeKind = "TRAIL_ASSIGNED" | "LESSON_ADDED";

/** Aviso da central de notificações (GET /notices). */
export interface Notice {
  id: string;
  kind: NoticeKind;
  title: string;
  body: string | null;
  /** Caminho interno do front (ex.: /trilhas/{id}). */
  link: string | null;
  read: boolean;
  createdAt: string;
}
