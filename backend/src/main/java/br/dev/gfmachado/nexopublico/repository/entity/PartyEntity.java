package br.dev.gfmachado.nexopublico.repository.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/** JPA entity of {@code core.partido}. */
@Entity
@Table(schema = "core", name = "partido")
public class PartyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Short id;

    @Column(name = "id_camara", nullable = false, unique = true) private Integer chamberId;
    @Column(name = "sigla", nullable = false) private String acronym;
    @Column(name = "nome", nullable = false) private String name;
    @Column(name = "carga_id", nullable = false) private Integer loadId;
    @Column(name = "atualizado_em", nullable = false) private OffsetDateTime updatedAt;

    public void update(int chamberId, String acronym, String name, int loadId, OffsetDateTime now) {
        this.chamberId = chamberId;
        this.acronym = acronym;
        this.name = name;
        this.loadId = loadId;
        this.updatedAt = now;
    }
}
