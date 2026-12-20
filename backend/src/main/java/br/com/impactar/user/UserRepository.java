package br.com.impactar.user;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

    /** Login e reset: já traz escola e diretoria (a resposta é montada fora da transação). */
    @EntityGraph(attributePaths = {"school", "school.directorate"})
    Optional<User> findByEmail(String email);

    /** Sessão (/auth/me, perfil): mesmo motivo do findByEmail. */
    @EntityGraph(attributePaths = {"school", "school.directorate"})
    Optional<User> findWithSchoolById(UUID id);

    boolean existsByEmail(String email);

    /** Importação CSV: usuários já cadastrados entre os e-mails do arquivo. */
    List<User> findByEmailIn(Collection<String> emails);

    /** Cadastro manual: o ID funcional é único (índice parcial uq_users_functional_id). */
    boolean existsByFunctionalIdAndIdNot(String functionalId, UUID id);

    boolean existsByFunctionalId(String functionalId);

    /** Importação CSV: donos dos IDs funcionais do arquivo. */
    List<User> findByFunctionalIdIn(Collection<String> functionalIds);

    /** Busca por nome ou e-mail (termo já em minúsculas). */
    @Query("""
            select u from User u
            where lower(u.name) like concat('%', :term, '%')
               or u.email like concat('%', :term, '%')
            """)
    Page<User> search(@Param("term") String term, Pageable pageable);

    /**
     * Update direto: não dispara @PreUpdate (updated_at continua refletindo
     * mudanças de cadastro) e não depende da entidade estar carregada.
     */
    @Modifying
    @Query("update User u set u.lastLoginAt = :at where u.id = :id")
    int updateLastLoginAt(@Param("id") UUID id, @Param("at") Instant at);

    /** Versão de sessão do usuário ativo; vazio se desativado ou removido. Roda a cada requisição. */
    @Query("select u.sessionVersion from User u where u.id = :id and u.active = true")
    Optional<Long> findActiveSessionVersion(@Param("id") UUID id);

    /** Invalida todos os JWTs já emitidos para o usuário. Também trava a linha até o commit. */
    @Modifying
    @Query("update User u set u.sessionVersion = u.sessionVersion + 1 where u.id = :id")
    int incrementSessionVersion(@Param("id") UUID id);

    /** Titular com os dados anonimizados (S5-02): a conta não pode ser editada nem reativada. */
    @Query(value = """
            select exists (select 1 from data_deletion_requests
                            where user_id = :id and status = 'COMPLETED')
            """, nativeQuery = true)
    boolean isAnonymized(@Param("id") UUID id);

    /** Trava a linha: renovação de sessão e logout geral do mesmo usuário rodam em fila. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findForUpdate(@Param("id") UUID id);
}
