package br.com.impactar.organization;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RegionalDirectorateRepository extends JpaRepository<RegionalDirectorate, UUID> {

    List<RegionalDirectorate> findAllByOrderByNameAsc();
}
