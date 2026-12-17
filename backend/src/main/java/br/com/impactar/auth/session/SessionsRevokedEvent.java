package br.com.impactar.auth.session;

import java.util.UUID;

/** Sessões do usuário derrubadas. As telas abertas são avisadas depois do commit (SessionEventHub). */
public record SessionsRevokedEvent(UUID userId) {
}
