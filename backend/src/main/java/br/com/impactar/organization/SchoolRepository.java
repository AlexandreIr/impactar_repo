package br.com.impactar.organization;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SchoolRepository extends JpaRepository<School, UUID> {

    List<School> findByDirectorateIdOrderByNameAsc(UUID directorateId);

    @Query("select new br.com.impactar.organization.SchoolRef(s.id, d.name, s.name) from School s join s.directorate d")
    List<SchoolRef> findAllRefs();

    /** Busca do formulário de usuário: por nome da escola ou da diretoria (term já em minúsculas). */
    @Query("""
            select new br.com.impactar.organization.SchoolRef(s.id, d.name, s.name)
            from School s join s.directorate d
            where lower(s.name) like concat('%', :term, '%') or lower(d.name) like concat('%', :term, '%')
            order by s.name
            """)
    List<SchoolRef> searchRefs(@Param("term") String term, Pageable pageable);

    /** Mesma busca, só nas escolas de uma diretoria (convite por diretoria, S3-04). */
    @Query("""
            select new br.com.impactar.organization.SchoolRef(s.id, d.name, s.name)
            from School s join s.directorate d
            where d.id = :directorateId and lower(s.name) like concat('%', :term, '%')
            order by s.name
            """)
    List<SchoolRef> searchRefsInDirectorate(@Param("directorateId") UUID directorateId, @Param("term") String term,
                                            Pageable pageable);
}
