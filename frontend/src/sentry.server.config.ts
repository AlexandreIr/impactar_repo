// Sentry no servidor Node.js (renderização e proxy.ts).
import * as Sentry from "@sentry/nextjs";

import { scrubBreadcrumb, scrubEvent, sentryBaseOptions } from "@/lib/sentry-privacy";

Sentry.init({
  ...sentryBaseOptions,
  beforeSend: (event) => scrubEvent(event),
  beforeBreadcrumb: (breadcrumb) => scrubBreadcrumb(breadcrumb),
});
