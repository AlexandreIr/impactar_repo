package br.com.impactar.audit;

import java.time.Instant;

/** null = sem filtro. search sem curingas escapados; to é exclusivo. */
public record AuditFilter(AuditCategory category, String search, Instant from, Instant to) {
}
