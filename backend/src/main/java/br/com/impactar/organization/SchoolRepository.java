package br.com.impactar.organization;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SchoolRepository extends JpaRepository<School, UUID> {

    List<School> findByDirectorateIdOrderByNameAsc(UUID directorateId);

    @Query("select new br.com.impactar.organization.SchoolRef(s.id, d.name, s.name) from School s join s.directorate d")
    List<SchoolRef> findAllRefs();
}
