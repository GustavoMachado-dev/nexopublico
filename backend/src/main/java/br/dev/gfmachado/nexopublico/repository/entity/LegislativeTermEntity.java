package br.dev.gfmachado.nexopublico.repository.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

/** JPA entity of {@code core.legislatura}. */
@Entity
@Table(schema = "core", name = "legislatura")
public class LegislativeTermEntity {

    @Id
    private Short id;

    @Column(name = "data_inicio", nullable = false) private LocalDate startDate;
    @Column(name = "data_fim", nullable = false) private LocalDate endDate;

    protected LegislativeTermEntity() {}

    public LegislativeTermEntity(short id, LocalDate startDate, LocalDate endDate) {
        this.id = id;
        this.startDate = startDate;
        this.endDate = endDate;
    }
}
