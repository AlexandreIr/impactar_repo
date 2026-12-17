package br.com.impactar.report;

import java.util.UUID;

/** Filtros do painel e da exportação. null = todos. */
public record ReportFilter(UUID directorateId, UUID schoolId, UUID trailId) {
}
