import { useSyncExternalStore } from "react";

import { noticeService } from "@/services/notice-service";

/**
 * Contador de avisos não lidos, compartilhado entre o sino e a página /notificacoes.
 * Fica fora do React porque cada página monta o próprio AppHeader: assim o número
 * não volta a zero a cada navegação.
 */
let count = 0;
/** Descarta respostas que saíram antes da última alteração local. */
let version = 0;
/** Gravações de "lida" ainda sem resposta. */
let pendingReads = 0;
const listeners = new Set<() => void>();

function set(next: number) {
  version++;
  count = Math.max(0, next);
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function useUnreadNotices(): number {
  return useSyncExternalStore(
    subscribe,
    () => count,
    () => 0,
  );
}

/** Falha silenciosa: o contador não pode atrapalhar a página. */
export async function refreshUnreadNotices(): Promise<void> {
  if (pendingReads > 0) return; // markNoticeRead recarrega quando a gravação terminar
  const requested = version;
  try {
    const next = await noticeService.unreadCount();
    if (requested === version) set(next);
  } catch {
    // mantém o último valor
  }
}

/**
 * Marca como lido na hora e recarrega o contador quando o servidor responder (com ou sem erro).
 * Clicar no aviso também navega: enquanto a gravação não termina, a página nova não consulta
 * o contador, que ainda viria com o valor antigo.
 */
export async function markNoticeRead(id: string): Promise<void> {
  pendingReads++;
  set(count - 1);
  try {
    await noticeService.markRead(id);
  } finally {
    pendingReads--;
    void refreshUnreadNotices();
  }
}

export async function markAllNoticesRead(): Promise<void> {
  await noticeService.markAllRead();
  set(0);
}
