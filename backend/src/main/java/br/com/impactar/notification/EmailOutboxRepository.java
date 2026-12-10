package br.com.impactar.notification;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmailOutboxRepository extends JpaRepository<EmailOutbox, UUID> {

    /** Uso da cota: enviados desde `since` + em envio agora. */
    interface QuotaUsage {
        Long getTotal();

        Long getBulk();
    }

    /**
     * Lock de transação: só uma instância por vez calcula a cota e reserva o lote
     * (evita estourar a cota com várias instâncias na AWS). false = outra instância está reservando.
     */
    @Query(value = "select pg_try_advisory_xact_lock(:key)", nativeQuery = true)
    boolean tryClaimLock(@Param("key") long key);

    @Query(value = """
            select count(*)                                          as total,
                   count(*) filter (where priority >= :bulkPriority) as bulk
              from email_outbox
             where (status = 'SENT' and sent_at >= :since)
                or status = 'SENDING'
            """, nativeQuery = true)
    QuotaUsage usageSince(@Param("since") Instant since, @Param("bulkPriority") int bulkPriority);

    /** Próximos da faixa, travados para esta transação (SKIP LOCKED: seguro com várias instâncias). */
    @Query(value = """
            select *
              from email_outbox
             where status = 'PENDING'
               and scheduled_at <= :now
               and priority between :minPriority and :maxPriority
             order by priority, scheduled_at
             limit :limit
               for update skip locked
            """, nativeQuery = true)
    List<EmailOutbox> lockDue(@Param("now") Instant now,
                              @Param("minPriority") int minPriority,
                              @Param("maxPriority") int maxPriority,
                              @Param("limit") int limit);

    /** Substitui e-mails pendentes do mesmo tipo/alvo (ex.: novo "reenviar acesso"). */
    @Modifying
    @Query("""
            update EmailOutbox e
               set e.status = br.com.impactar.notification.EmailStatus.CANCELLED,
                   e.lastError = :reason, e.htmlBody = null, e.textBody = null
             where e.refId = :refId
               and e.kind in :kinds
               and e.status = br.com.impactar.notification.EmailStatus.PENDING
            """)
    int cancelPending(@Param("refId") UUID refId,
                      @Param("kinds") Collection<EmailKind> kinds,
                      @Param("reason") String reason);

    /** Instância caiu no meio do envio: devolve para a fila. */
    @Modifying
    @Query("""
            update EmailOutbox e
               set e.status = br.com.impactar.notification.EmailStatus.PENDING, e.claimedAt = null
             where e.status = br.com.impactar.notification.EmailStatus.SENDING
               and e.claimedAt < :before
            """)
    int releaseStuck(@Param("before") Instant before);

    @Modifying
    @Query("""
            delete from EmailOutbox e
             where e.status in :statuses
               and e.createdAt < :before
            """)
    int deleteFinishedBefore(@Param("statuses") Collection<EmailStatus> statuses, @Param("before") Instant before);
}
