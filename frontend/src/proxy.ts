// Next.js 16+: arquivo src/proxy.ts com função `proxy`.
import { NextResponse, type NextRequest } from "next/server";

import {
  AUTH_COOKIE,
  CHANGE_PASSWORD_PATH,
  LOGIN_PATH,
  REFRESH_COOKIE,
  TERMS_PATH,
  decodeToken,
  homeFor,
} from "@/lib/auth";
import type { SessionPayload } from "@/types/auth";

/** Páginas acessíveis com ou sem login. */
const PUBLIC_PATHS = ["/validar", "/esqueci-senha", "/redefinir-senha", "/convite"];

/** Backend (mesma variável do next.config.ts). */
const API_URL = process.env.API_URL ?? "http://localhost:8080";

/** O Render free pode levar ~50 s para acordar; não seguramos a navegação tanto tempo. */
const REFRESH_TIMEOUT_MS = 8000;

interface ServerRefresh {
  session: SessionPayload | null;
  /** Set-Cookie do backend (novo par ou limpeza), repassados ao navegador. */
  setCookies: string[];
}

/**
 * JWT expirado (cookie some após 15 min) mas há refresh: renova aqui no servidor,
 * para que F5 e links diretos não mandem o usuário ao login.
 * Falha de rede/timeout: segue sem sessão (o usuário vê o login; nada é apagado).
 */
async function refreshOnServer(request: NextRequest): Promise<ServerRefresh | null> {
  try {
    const response = await fetch(`${API_URL}/api/auth/refresh`, {
      method: "POST",
      headers: {
        cookie: request.headers.get("cookie") ?? "",
        "user-agent": request.headers.get("user-agent") ?? "",
        "x-forwarded-for": request.headers.get("x-forwarded-for") ?? "",
      },
      cache: "no-store",
      signal: AbortSignal.timeout(REFRESH_TIMEOUT_MS),
    });
    const setCookies = response.headers.getSetCookie();
    const accessToken = response.ok ? cookieValue(setCookies, AUTH_COOKIE) : null;
    return { session: accessToken ? decodeToken(accessToken) : null, setCookies };
  } catch {
    return null;
  }
}

function cookieValue(setCookies: string[], name: string): string | null {
  for (const header of setCookies) {
    const [pair] = header.split(";");
    const index = pair.indexOf("=");
    if (index > 0 && pair.slice(0, index).trim() === name) {
      return pair.slice(index + 1) || null;
    }
  }
  return null;
}

/** Cabeçalho Cookie da requisição com os valores novos (para o que renderiza no servidor). */
function requestHeadersWith(request: NextRequest, setCookies: string[]): Headers {
  const jar = new Map(request.cookies.getAll().map((cookie) => [cookie.name, cookie.value]));
  for (const header of setCookies) {
    const [pair] = header.split(";");
    const index = pair.indexOf("=");
    if (index <= 0) continue;
    const name = pair.slice(0, index).trim();
    const value = pair.slice(index + 1);
    if (value) jar.set(name, value);
    else jar.delete(name);
  }
  const headers = new Headers(request.headers);
  headers.set("cookie", [...jar].map(([name, value]) => `${name}=${value}`).join("; "));
  return headers;
}

/** Decide a rota a partir da sessão (sem efeitos colaterais). null = seguir para a página. */
function route(request: NextRequest, session: SessionPayload | null): URL | null {
  const { pathname, search } = request.nextUrl;

  // Sem sessão: só o login é acessível.
  if (!session) {
    if (pathname === LOGIN_PATH) return null;
    const loginUrl = new URL(LOGIN_PATH, request.url);
    if (pathname !== "/") loginUrl.searchParams.set("next", pathname + search);
    return loginUrl;
  }

  // Primeiro acesso (D5): 1º aceitar o termo, 2º trocar a senha.
  if (session.tc) {
    return pathname === TERMS_PATH ? null : new URL(TERMS_PATH, request.url);
  }
  if (session.mcp) {
    // /termos continua legível durante a troca de senha (só leitura).
    if (pathname === CHANGE_PASSWORD_PATH || pathname === TERMS_PATH) return null;
    return new URL(CHANGE_PASSWORD_PATH, request.url);
  }

  const home = new URL(homeFor(session.role), request.url);

  if (pathname === "/" || pathname === LOGIN_PATH || pathname === CHANGE_PASSWORD_PATH) {
    return home;
  }

  // Acesso por perfil (o backend aplica as mesmas regras na API).
  if (pathname.startsWith("/admin") && session.role !== "ADMIN") return home;
  if (pathname.startsWith("/instrutor") && session.role === "STUDENT") return home;

  return null;
}

export async function proxy(request: NextRequest) {
  const { pathname } = request.nextUrl;

  if (PUBLIC_PATHS.some((path) => pathname === path || pathname.startsWith(`${path}/`))) {
    return NextResponse.next();
  }

  const token = request.cookies.get(AUTH_COOKIE)?.value;
  let session = token ? decodeToken(token) : null;
  let setCookies: string[] = [];

  if (!session && request.cookies.has(REFRESH_COOKIE)) {
    const refreshed = await refreshOnServer(request);
    if (refreshed) {
      session = refreshed.session;
      setCookies = refreshed.setCookies;
    }
  }

  const redirect = route(request, session);
  const response = redirect
    ? NextResponse.redirect(redirect)
    : setCookies.length > 0
      ? NextResponse.next({ request: { headers: requestHeadersWith(request, setCookies) } })
      : NextResponse.next();

  for (const header of setCookies) {
    response.headers.append("set-cookie", header);
  }
  return response;
}

export const config = {
  matcher: ["/((?!api|_next/static|_next/image|favicon.ico|.*\\.(?:png|jpg|jpeg|svg|gif|webp|ico)$).*)"],
};
