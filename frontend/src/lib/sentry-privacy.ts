/**
 * LGPD: o que sai para o Sentry passa por aqui (client, server e edge).
 * Mascara e-mails, JWTs, o token dos links (?token=...) e o do convite (/convite/{token}),
 * e remove cookies, corpo e headers da requisição.
 */

const EMAIL = /[\w.+-]+@[\w-]+(\.[\w-]+)+/g;
const JWT = /eyJ[\w-]+\.[\w-]+\.[\w-]+/g;
const INVITE_PATH = /(\/(?:convite|invites)\/)[\w-]{20,}/g;
const SECRET_PARAM = /((?:token|password|senha|code)=)[^&\s"']+/gi;

export function scrubText<T extends string | undefined>(value: T): T {
  if (!value) return value;
  return value
    .replace(EMAIL, "[email]")
    .replace(JWT, "[jwt]")
    .replace(INVITE_PATH, "$1[Filtered]")
    .replace(SECRET_PARAM, "$1[Filtered]") as T;
}

function scrubRecord(data: Record<string, unknown> | undefined) {
  if (!data) return;
  for (const [key, value] of Object.entries(data)) {
    if (typeof value === "string") data[key] = scrubText(value);
  }
}

/** Formato mínimo de um evento do Sentry usado aqui (compatível com ErrorEvent). */
interface ScrubbableEvent {
  message?: string;
  user?: unknown;
  request?: {
    url?: string;
    query_string?: unknown;
    cookies?: unknown;
    data?: unknown;
    headers?: Record<string, string>;
  };
  exception?: { values?: { value?: string }[] };
  breadcrumbs?: { message?: string; data?: Record<string, unknown> }[];
}

export function scrubEvent<T extends ScrubbableEvent>(event: T): T {
  event.message = scrubText(event.message);
  delete event.user;

  if (event.request) {
    event.request.url = scrubText(event.request.url);
    delete event.request.query_string;
    delete event.request.cookies;
    delete event.request.data;
    delete event.request.headers;
  }

  for (const exception of event.exception?.values ?? []) {
    exception.value = scrubText(exception.value);
  }

  for (const breadcrumb of event.breadcrumbs ?? []) {
    breadcrumb.message = scrubText(breadcrumb.message);
    scrubRecord(breadcrumb.data);
  }
  return event;
}

export function scrubBreadcrumb<T extends { message?: string; data?: Record<string, unknown> }>(breadcrumb: T): T {
  breadcrumb.message = scrubText(breadcrumb.message);
  scrubRecord(breadcrumb.data);
  return breadcrumb;
}

/** Opções comuns aos três runtimes. DSN vazio = Sentry desligado. */
export const sentryBaseOptions = {
  dsn: process.env.NEXT_PUBLIC_SENTRY_DSN,
  enabled: Boolean(process.env.NEXT_PUBLIC_SENTRY_DSN),
  environment: process.env.NEXT_PUBLIC_SENTRY_ENVIRONMENT ?? "local",
  // Só erros por enquanto (cota do plano free)
  tracesSampleRate: 0,
  // v11 coleta tudo por padrão: desliga dados do usuário, cookies e corpos HTTP
  dataCollection: { userInfo: false, cookies: false, httpBodies: [] },
};
