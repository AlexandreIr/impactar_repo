package br.com.impactar.invite;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InviteLinkRepository extends JpaRepository<InviteLink, UUID> {

    @Override
    @EntityGraph(attributePaths = "directorate")
    Page<InviteLink> findAll(Pageable pageable);

    @EntityGraph(attributePaths = "directorate")
    Optional<InviteLink> findByTokenHash(String tokenHash);

    /**
     * Conta um uso se o convite ainda valer. O update trava a linha e reavalia a condição:
     * confirmações simultâneas não passam do limite, e revogar vale na hora.
     *
     * @return 1 = uso contado; 0 = revogado, expirado ou esgotado
     */
    @Modifying
    @Query(value = """
            update invite_links
               set used_count = used_count + 1
             where id = :id
               and revoked_at is null
               and (expires_at is null or expires_at > :now)
               and (max_uses is null or used_count < max_uses)
            """, nativeQuery = true)
    int claimUse(@Param("id") UUID id, @Param("now") Instant now);
}
