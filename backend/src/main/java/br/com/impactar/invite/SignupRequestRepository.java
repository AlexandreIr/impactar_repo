package br.com.impactar.invite;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SignupRequestRepository extends JpaRepository<SignupRequest, UUID> {

    /** Trava a linha: clique duplo no link confirma uma vez só. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from SignupRequest s where s.tokenHash = :hash")
    Optional<SignupRequest> findForUpdate(@Param("hash") String hash);

    @Modifying
    @Query("delete from SignupRequest s where s.email = :email")
    int deleteByEmail(@Param("email") String email);

    @Modifying
    @Query("delete from SignupRequest s where s.expiresAt < :before")
    int deleteExpiredBefore(@Param("before") Instant before);
}
