package br.com.impactar.notice;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NoticeRepository extends JpaRepository<Notice, UUID> {

    Page<Notice> findByUserId(UUID userId, Pageable pageable);

    Optional<Notice> findByIdAndUserId(UUID id, UUID userId);

    long countByUserIdAndReadAtIsNull(UUID userId);

    @Modifying
    @Query("update Notice n set n.readAt = :now where n.userId = :userId and n.readAt is null")
    int markAllRead(@Param("userId") UUID userId, @Param("now") Instant now);

    /** Não lidos (readAt nulo) nunca entram na comparação e ficam guardados. */
    @Modifying
    @Query("delete from Notice n where n.readAt < :before")
    int deleteReadBefore(@Param("before") Instant before);
}
