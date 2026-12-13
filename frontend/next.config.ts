import type { NextConfig } from "next";
import { withSentryConfig } from "@sentry/nextjs/config";

// O front faz proxy de /api/* para o backend: mesma origem para o navegador,
// cookie httpOnly funciona em dev e produção e não há CORS para configurar.
// API_URL é lida no build — em produção, defina-a antes de rodar o build.
const apiUrl = process.env.API_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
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
