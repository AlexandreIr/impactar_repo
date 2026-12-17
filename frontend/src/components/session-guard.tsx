"use client";

import { useEffect } from "react";
import { usePathname } from "next/navigation";

import { getErrorStatus } from "@/lib/api";
import { LOGIN_PATH, isPublicPath } from "@/lib/auth";
import { authService } from "@/services/auth-service";

const EVENTS_URL = "/api/auth/session/events";
const MAX_RETRY_MS = 30_000;

/**
 * "Sair de todos os dispositivos" imediato: o backend avisa esta tela por SSE quando a sessão cai.
 * O aviso só dispara uma consulta a /auth/me; se a sessão acabou, o axios (lib/api.ts) vai ao login.
 * Quem bloqueia o acesso é o backend, mesmo que esta conexão falhe.
 *
 * Aba em segundo plano não mantém conexão: ao voltar para ela, a sessão é conferida na hora.
 */
export function SessionGuard() {
  const pathname = usePathname();
  const active = pathname !== LOGIN_PATH && !isPublicPath(pathname);

  useEffect(() => {
    if (!active) return;

    let source: EventSource | null = null;
    let timer: number | undefined;
    let failures = 0;
    let checking = false;
    let stopped = false;

    function close() {
      source?.close();
      source = null;
      window.clearTimeout(timer);
    }

    function open() {
      if (stopped || source || document.visibilityState !== "visible") return;
      window.clearTimeout(timer);

      const current = new EventSource(EVENTS_URL);
      source = current;
      current.addEventListener("ready", () => {
        failures = 0;
      });
      current.addEventListener("session-revoked", () => void check());
      current.onerror = () => {
        // CONNECTING: fim normal da conexão, o navegador reconecta sozinho.
        // CLOSED: resposta de erro. 401 = JWT vencido ou revogado; confere já e só depois espaça.
        if (source !== current || current.readyState !== EventSource.CLOSED) return;
        close();
        if (failures === 0) void check();
        else scheduleOpen();
        failures += 1;
      };
    }

    function scheduleOpen() {
      timer = window.setTimeout(open, Math.min(MAX_RETRY_MS, 1000 * 2 ** failures));
    }

    async function check() {
      if (checking) return;
      checking = true;
      close();
      try {
        // 401 aqui: o axios renova a sessão ou, se ela foi encerrada, redireciona ao login
        await authService.me();
        open();
      } catch (error) {
        if (!stopped && getErrorStatus(error) !== 401) {
          failures += 1;
          scheduleOpen();
        }
      } finally {
        checking = false;
      }
    }

    function handleVisibility() {
      if (document.visibilityState === "visible") open();
      else close();
    }

    open();
    document.addEventListener("visibilitychange", handleVisibility);
    return () => {
      stopped = true;
      document.removeEventListener("visibilitychange", handleVisibility);
      close();
    };
  }, [active]);

  return null;
}
