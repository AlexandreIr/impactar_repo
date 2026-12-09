package br.com.impactar.organization;

import br.com.impactar.shared.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Diretoria de ensino. Sem telas nesta sprint: dados entram depois. */
@Entity
@Table(name = "regional_directorates")
public class RegionalDirectorate extends BaseEntity {

    @Column(nullable = false, length = 150)
    private String name;

    protected RegionalDirectorate() {
        // JPA
    }

    public RegionalDirectorate(String name) {
        rename(name);
    }

    public void rename(String name) {
        this.name = name.trim();
    }

    public String getName() {
        return name;
    }
}
