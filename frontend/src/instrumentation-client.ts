// Sentry no navegador. Sem Session Replay (grava a tela do usuário; LGPD).
import * as Sentry from "@sentry/nextjs";

import { scrubBreadcrumb, scrubEvent, sentryBaseOptions } from "@/lib/sentry-privacy";

Sentry.init({
  ...sentryBaseOptions,
  beforeSend: (event) => scrubEvent(event),
  beforeBreadcrumb: (breadcrumb) => scrubBreadcrumb(breadcrumb),
});

export const onRouterTransitionStart = Sentry.captureRouterTransitionStart;
