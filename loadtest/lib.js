// Funções comuns dos testes de carga (k6). Ver loadtest/README.md.
import http from "k6/http";
import { check, fail } from "k6";

export const BASE_URL = (__ENV.BASE_URL || "").replace(/\/$/, "");
if (!BASE_URL) fail("Defina BASE_URL (ex.: -e BASE_URL=https://seu-front.vercel.app)");

/** A API fica atrás do front (rewrites /api/*), como no navegador. */
export const API = `${BASE_URL}/api`;

const JSON_HEADERS = { "Content-Type": "application/json" };
const FIRST_TRY_OK = http.expectedStatuses({ min: 200, max: 399 }, 401);

/** Contas de teste: arquivo JSON [{ "email": "...", "password": "..." }]. Nunca contas reais. */
export function loadAccounts() {
  const path = __ENV.ACCOUNTS_FILE || "./accounts.json";
  const accounts = JSON.parse(open(path));
  if (!Array.isArray(accounts) || accounts.length === 0) fail(`Nenhuma conta em ${path}`);
  return accounts;
}

/** Conta do VU atual: cada VU usa sempre a mesma, em rodízio. */
export function accountFor(accounts) {
  return accounts[(__VU - 1) % accounts.length];
}

/** Login. Os cookies (impactar_token e impactar_refresh) ficam no cookie jar do próprio VU. */
export function login(account) {
  const res = http.post(`${API}/auth/login`, JSON.stringify(account), {
    headers: JSON_HEADERS,
    tags: { name: "POST /auth/login" },
  });
  const ok = check(res, { "login 200": (r) => r.status === 200 });
  if (!ok) {
    // 429 = rate limiting de login (ver README: contas por VU ou RATE_LIMIT_ENABLED=false)
    console.error(`login falhou para ${account.email}: HTTP ${res.status}`);
  }
  return ok;
}

/** Renova a sessão (o token de acesso dura 15 min). */
function refresh() {
  const res = http.post(`${API}/auth/refresh`, null, { tags: { name: "POST /auth/refresh" } });
  return res.status === 200;
}

/**
 * Requisição autenticada. Num 401 (token vencido), renova a sessão uma vez e repete,
 * como o axios do front faz.
 */
export function api(method, path, body, name) {
  const params = { headers: JSON_HEADERS, tags: { name: name || `${method} ${path}` } };
  const payload = body === undefined ? null : JSON.stringify(body);
  // Na primeira tentativa, 401 é esperado (token vencido) e não conta como falha
  let res = http.request(method, `${API}${path}`, payload, { ...params, responseCallback: FIRST_TRY_OK });
  if (res.status === 401 && refresh()) {
    res = http.request(method, `${API}${path}`, payload, params);
  }
  return res;
}

export function json(res) {
  try {
    return res.json();
  } catch {
    return null;
  }
}
