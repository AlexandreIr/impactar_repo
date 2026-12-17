package br.com.impactar.notice.dto;

import java.time.Instant;
import java.util.UUID;

import br.com.impactar.notice.Notice;
import br.com.impactar.notice.NoticeKind;

public record NoticeResponse(
        UUID id,
        NoticeKind kind,
        String title,
        String body,
        String link,
        boolean read,
        Instant createdAt
) {

    public static NoticeResponse from(Notice notice) {
        return new NoticeResponse(
                notice.getId(),
                notice.getKind(),
                notice.getTitle(),
                notice.getBody(),
                notice.getLink(),
                notice.getReadAt() != null,
                notice.getCreatedAt());
    }
}
