package br.com.impactar.privacy.dto;

import java.time.Instant;

/** Pedido aberto do titular; requestedAt null = nenhum pedido aberto. */
public record DeletionStatusResponse(boolean pending, Instant requestedAt) {

    public static final DeletionStatusResponse NONE = new DeletionStatusResponse(false, null);
}
