package br.com.impactar.privacy.dto;

import java.time.Instant;
import java.util.UUID;

/** Pedido aberto, para o admin efetivar em Usuários. */
public record DeletionRequestResponse(UUID id, UUID userId, String name, String email, Instant requestedAt) {
}
