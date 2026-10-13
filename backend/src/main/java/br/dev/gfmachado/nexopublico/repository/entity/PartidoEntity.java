package br.dev.gfmachado.nexopublico.repository.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

@Entity
@Table(schema = "core", name = "partido")
public class PartidoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Short id;

    @Column(name = "id_camara", nullable = false, unique = true) private Integer idCamara;
    @Column(nullable = false) private String sigla;
    @Column(nullable = false) private String nome;
    @Column(name = "carga_id", nullable = false) private Integer cargaId;
    @Column(name = "atualizado_em", nullable = false) private OffsetDateTime atualizadoEm;

    public void atualizar(int idCamara, String sigla, String nome, int cargaId, OffsetDateTime agora) {
        this.idCamara = idCamara;
        this.sigla = sigla;
        this.nome = nome;
        this.cargaId = cargaId;
        this.atualizadoEm = agora;
    }
}
