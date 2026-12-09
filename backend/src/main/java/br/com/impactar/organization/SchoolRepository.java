package br.com.impactar.organization;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SchoolRepository extends JpaRepository<School, UUID> {

    List<School> findByDirectorateIdOrderByNameAsc(UUID directorateId);
}
