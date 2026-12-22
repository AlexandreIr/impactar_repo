/**
 * Cabeçalhos de segurança do front-end (S6-04). Aplicados a todas as rotas em next.config.ts.
 *
 * CSP: começa em modo "report-only" (só registra, não bloqueia) até ser validada em homologação
 * com YouTube, VLibras e Sentry. Para passar a bloquear: CSP_MODE=enforce no build.
 * Com NEXT_PUBLIC_SENTRY_DSN definido, as violações vão para o Sentry.
 *
 * A API não precisa de CORS: o navegador só fala com este domínio (rewrites de /api/*).
 */

const isDev = process.env.NODE_ENV !== "production";

/** Endpoint de relatórios de CSP do Sentry, montado a partir do DSN (https://KEY@HOST/PROJECT). */
function sentryCspReportUri(dsn: string | undefined): string | null {
  if (!dsn) return null;
  try {
    const url = new URL(dsn);
    const projectId = url.pathname.replace(/^\//, "");
    if (!url.username || !projectId) return null;
    return `${url.protocol}//${url.host}/api/${projectId}/security/?sentry_key=${url.username}`;
  } catch {
    return null;
  }
}

function contentSecurityPolicy(enforce: boolean): string {
  const directives: Record<string, string[]> = {
    "default-src": ["'self'"],
    // Next.js injeta scripts inline na hidratação; nonce exigiria renderizar tudo dinamicamente.
    // VLibras usa WebAssembly (Unity). Em dev, o Next usa eval para o recarregamento rápido.
    "script-src": [
      "'self'",
      "'unsafe-inline'",
      "'wasm-unsafe-eval'",
      "https://www.youtube.com",
      "https://s.ytimg.com",
      "https://vlibras.gov.br",
      "https://*.vlibras.gov.br",
      ...(isDev ? ["'unsafe-eval'"] : []),
    ],
    "style-src": ["'self'", "'unsafe-inline'", "https://vlibras.gov.br", "https://*.vlibras.gov.br"],
    // Capas de cursos e trilhas são URLs cadastradas pelo admin: qualquer origem HTTPS
    "img-src": ["'self'", "data:", "blob:", "https:"],
    "font-src": ["'self'", "data:", "https://vlibras.gov.br", "https://*.vlibras.gov.br"],
    "connect-src": [
      "'self'",
      "https://*.sentry.io",
      "https://vlibras.gov.br",
      "https://*.vlibras.gov.br",
      ...(isDev ? ["ws:"] : []),
    ],
    "media-src": ["'self'", "blob:", "https://vlibras.gov.br", "https://*.vlibras.gov.br"],
    "frame-src": ["https://www.youtube-nocookie.com", "https://www.youtube.com"],
    "worker-src": ["'self'", "blob:"],
    "object-src": ["'none'"],
    "base-uri": ["'self'"],
    "form-action": ["'self'"],
    "frame-ancestors": ["'none'"],
  };

  const reportUri = sentryCspReportUri(process.env.NEXT_PUBLIC_SENTRY_DSN);
  const parts = Object.entries(directives).map(([name, values]) => `${name} ${values.join(" ")}`);
  // Só vale em modo enforce: em report-only o navegador ignora e avisa no Console a cada página
  if (enforce && !isDev) parts.push("upgrade-insecure-requests");
  if (reportUri) parts.push(`report-uri ${reportUri}`);
  return parts.join("; ");
}

export function securityHeaders(): { key: string; value: string }[] {
  const enforce = process.env.CSP_MODE === "enforce";
  const headers = [
    {
      key: enforce ? "Content-Security-Policy" : "Content-Security-Policy-Report-Only",
      value: contentSecurityPolicy(enforce),
    },
    { key: "X-Content-Type-Options", value: "nosniff" },
    // A plataforma não pode ser embutida em outro site (clickjacking)
    { key: "X-Frame-Options", value: "DENY" },
    { key: "Referrer-Policy", value: "strict-origin-when-cross-origin" },
    // Não restringe autoplay, fullscreen, encrypted-media nem picture-in-picture: o player do YouTube usa
    {
      key: "Permissions-Policy",
      value: "camera=(), microphone=(), geolocation=(), payment=(), usb=(), browsing-topics=()",
    },
  ];
  // HSTS só em produção (HTTPS): o navegador passa a recusar HTTP neste domínio por 2 anos
  if (!isDev) {
    headers.push({ key: "Strict-Transport-Security", value: "max-age=63072000; includeSubDomains" });
  }
  return headers;
}
