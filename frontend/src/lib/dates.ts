/** Data sem hora (AAAA-MM-DD) em dd/mm/aaaa. Não usa Date: o fuso poderia mudar o dia. */
export function formatDateOnly(isoDate: string): string {
  return isoDate.split("-").reverse().join("/");
}

/** Hoje em São Paulo, no formato AAAA-MM-DD (min de campos de data). */
export function todayInSaoPaulo(): string {
  return new Intl.DateTimeFormat("en-CA", {
    timeZone: "America/Sao_Paulo",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(new Date());
}
