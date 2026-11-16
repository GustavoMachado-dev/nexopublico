package br.dev.gfmachado.nexopublico.repository.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/** Maps only the columns used so far; the rest of core.deputado comes in as needed. */
@Entity
@Table(schema = "core", name = "deputado")
public class DeputyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "id_camara", nullable = false, unique = true) private Integer chamberId;
    @Column(name = "nome_parlamentar", nullable = false) private String parliamentaryName;
    @Column(name = "carga_id", nullable = false) private Integer loadId;
    @Column(name = "atualizado_em", nullable = false) private OffsetDateTime updatedAt;

    public Integer getId() { return id; }
    public Integer getChamberId() { return chamberId; }
    public String getParliamentaryName() { return parliamentaryName; }
}
