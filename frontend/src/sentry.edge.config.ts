// Sentry no runtime edge.
import * as Sentry from "@sentry/nextjs";

import { scrubBreadcrumb, scrubEvent, sentryBaseOptions } from "@/lib/sentry-privacy";

Sentry.init({
  ...sentryBaseOptions,
  beforeSend: (event) => scrubEvent(event),
  beforeBreadcrumb: (breadcrumb) => scrubBreadcrumb(breadcrumb),
});
