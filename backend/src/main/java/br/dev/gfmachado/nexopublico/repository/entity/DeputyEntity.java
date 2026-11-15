package br.dev.gfmachado.nexopublico.repository.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/** Mapeia só as colunas usadas até agora; as demais de core.deputado entram conforme a necessidade. */
@Entity
@Table(schema = "core", name = "deputado")
public class DeputyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "id_camara", nullable = false, unique = true) private Integer idCamara;
    @Column(name = "nome_parlamentar", nullable = false) private String nomeParlamentar;
    @Column(name = "carga_id", nullable = false) private Integer cargaId;
    @Column(name = "atualizado_em", nullable = false) private OffsetDateTime atualizadoEm;

    public Integer getId() { return id; }
    public Integer getChamberId() { return idCamara; }
    public String getParliamentaryName() { return nomeParlamentar; }
}
