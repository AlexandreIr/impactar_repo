package br.com.impactar.organization;

import br.com.impactar.shared.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Escola, sempre vinculada a uma diretoria de ensino. */
@Entity
@Table(name = "schools")
public class School extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "directorate_id", nullable = false)
    private RegionalDirectorate directorate;

    @Column(nullable = false, length = 200)
    private String name;

    protected School() {
        // JPA
    }

    public School(RegionalDirectorate directorate, String name) {
        this.directorate = directorate;
        rename(name);
    }

    public void rename(String name) {
        this.name = name.trim();
    }

    public void moveTo(RegionalDirectorate directorate) {
        this.directorate = directorate;
    }

    public RegionalDirectorate getDirectorate() {
        return directorate;
    }

    public String getName() {
        return name;
    }
}
