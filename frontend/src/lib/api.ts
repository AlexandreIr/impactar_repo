import axios, { type InternalAxiosRequestConfig } from "axios";

import { LOGIN_PATH } from "@/lib/auth";

/** Cliente HTTP para componentes client-side. /api é repassado ao backend pelo next.config.ts. */
export const api = axios.create({
  baseURL: "/api",
  withCredentials: true,
  headers: { "Content-Type": "application/json" },
});

/** Rotas em que um 401 é resposta normal e não deve disparar refresh. */
const NO_REFRESH_ENDPOINTS = [
  "/auth/login",
  "/auth/logout",
  "/auth/refresh",
  "/auth/forgot-password",
  "/auth/reset-password",
];

type RetriableConfig = InternalAxiosRequestConfig & { _retried?: boolean };

let refreshing: Promise<void> | null = null;

/**
 * Renova a sessão (JWT de 15 min) com o cookie de refresh.
 * Requisições que falham ao mesmo tempo aguardam a mesma promessa: um único POST /auth/refresh.
 * Usa um axios "cru" para não passar pelo interceptor abaixo.
 */
export function refreshSession(): Promise<void> {
  if (refreshing) return refreshing;

  const pending = axios
    .post("/api/auth/refresh", null, { withCredentials: true })
    .then(() => undefined)
    .finally(() => {
      refreshing = null;
    });
  refreshing = pending;
  return pending;
}

async function goToLogin() {
  await axios.post("/api/auth/logout", null, { withCredentials: true }).catch(() => undefined);
  const next = window.location.pathname + window.location.search;
  window.location.assign(next && next !== "/" ? `${LOGIN_PATH}?next=${encodeURIComponent(next)}` : LOGIN_PATH);
}

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const status: number | undefined = error?.response?.status;
    const config = error?.config as RetriableConfig | undefined;
    const url = config?.url ?? "";
    const skip = NO_REFRESH_ENDPOINTS.some((endpoint) => url.includes(endpoint));

    if (typeof window === "undefined" || status !== 401 || !config || skip) {
      return Promise.reject(error);
    }

    // 1ª vez: renova a sessão e repete a requisição original.
    if (!config._retried) {
      config._retried = true;
      try {
        await refreshSession();
        return api(config);
      } catch {
        // refresh recusado: cai no logout abaixo
      }
    }

    // Refresh falhou (sessão expirada/revogada) ou o 401 persistiu: volta ao login.
    if (window.location.pathname !== LOGIN_PATH) {
      await goToLogin();
    }
    return Promise.reject(error);
  },
);

/** Status HTTP de um erro do axios (undefined se não houve resposta). */
export function getErrorStatus(error: unknown): number | undefined {
  return axios.isAxiosError(error) ? error.response?.status : undefined;
}

/** Extrai a mensagem amigável (campo "detail" do ProblemDetail do backend). */
export function getErrorMessage(error: unknown, fallback = "Erro inesperado. Tente novamente."): string {
  if (axios.isAxiosError(error)) {
    if (!error.response) return "Não foi possível conectar ao servidor.";
    const data = error.response.data as { detail?: string } | undefined;
    if (data?.detail) return data.detail;
  }
  return fallback;
}
