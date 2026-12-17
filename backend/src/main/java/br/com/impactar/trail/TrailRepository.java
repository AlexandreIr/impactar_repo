package br.com.impactar.trail;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TrailRepository extends JpaRepository<Trail, UUID> {

    List<Trail> findAllByOrderByUpdatedAtDesc();

    List<Trail> findByPublishedTrueOrderByTitleAsc();

    /** Trava a trilha: atribuições simultâneas da mesma trilha rodam em fila. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Trail t where t.id = :id")
    Optional<Trail> findForUpdate(@Param("id") UUID id);
}
