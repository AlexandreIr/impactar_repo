const relative = new Intl.RelativeTimeFormat("pt-BR", { numeric: "auto" });

const MINUTE = 60;
const HOUR = 60 * MINUTE;
const DAY = 24 * HOUR;

/** "agora", "há 5 minutos", "há 3 horas", "ontem"; a partir de 7 dias, a data. */
export function formatRelativeTime(iso: string): string {
  const date = new Date(iso);
  const seconds = Math.max(0, Math.floor((Date.now() - date.getTime()) / 1000));

  if (seconds < MINUTE) return "agora";
  if (seconds < HOUR) return relative.format(-Math.floor(seconds / MINUTE), "minute");
  if (seconds < DAY) return relative.format(-Math.floor(seconds / HOUR), "hour");
  if (seconds < 7 * DAY) return relative.format(-Math.floor(seconds / DAY), "day");
  return date.toLocaleDateString("pt-BR", { timeZone: "America/Sao_Paulo" });
}
