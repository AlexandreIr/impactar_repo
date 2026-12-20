import type { NextConfig } from "next";
import { withSentryConfig } from "@sentry/nextjs/config";

import { securityHeaders } from "./security-headers";

// O front faz proxy de /api/* para o backend: mesma origem para o navegador,
// cookie httpOnly funciona em dev e produção e não há CORS para configurar.
// API_URL é lida no build — em produção, defina-a antes de rodar o build.
const apiUrl = process.env.API_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  // Não anuncia "X-Powered-By: Next.js" (S6-04)
  poweredByHeader: false,
  // Cabeçalhos de segurança em todas as rotas (S6-04): security-headers.ts
  async headers() {
    return [{ source: "/:path*", headers: securityHeaders() }];
  },
  // Importações e convites passaram para dentro de Usuários: favoritos antigos continuam funcionando
  async redirects() {
    return [
      { source: "/admin/importacoes", destination: "/admin/usuarios/importar", permanent: true },
      { source: "/admin/convites", destination: "/admin/usuarios/convites", permanent: true },
    ];
  },
  async rewrites() {
    return [
      {
        source: "/api/:path*",
        destination: `${apiUrl}/api/:path*`,
      },
    ];
  },
};

// Sentry (S1-05). Source maps só sobem com SENTRY_AUTH_TOKEN (Vercel); sem ele, o build segue normal.
export default withSentryConfig(nextConfig, {
  org: process.env.SENTRY_ORG,
  project: process.env.SENTRY_PROJECT,
  authToken: process.env.SENTRY_AUTH_TOKEN,
  silent: !process.env.CI,
  widenClientFileUpload: true,
});
