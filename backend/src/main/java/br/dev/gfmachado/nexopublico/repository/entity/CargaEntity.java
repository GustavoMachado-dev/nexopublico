package br.dev.gfmachado.nexopublico.repository.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Entity
@Table(schema = "controle", name = "carga")
public class CargaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false) private String fonte;
    @Column(nullable = false) private String recurso;
    @Column(nullable = false) private String origem;
    @Column(name = "versao_api", nullable = false) private String versaoApi;
    @Column(name = "versao_mapeamento", nullable = false) private Short versaoMapeamento;
    @Column(name = "referencia_inicio") private LocalDate referenciaInicio;
    @Column(name = "referencia_fim") private LocalDate referenciaFim;
    @Column(name = "hash_conteudo") private byte[] hashConteudo;
    @Column(name = "arquivo_bruto") private String arquivoBruto;
    @Column(nullable = false) private String status;
    @Column(name = "iniciada_em", nullable = false) private OffsetDateTime iniciadaEm;
    @Column(name = "concluida_em") private OffsetDateTime concluidaEm;
    @Column(name = "linhas_lidas") private Integer linhasLidas;
    @Column(name = "linhas_gravadas") private Integer linhasGravadas;
    private String erro;

    public Integer getId() { return id; }
    public byte[] getHashConteudo() { return hashConteudo; }

    public void setFonte(String fonte) { this.fonte = fonte; }
    public void setRecurso(String recurso) { this.recurso = recurso; }
    public void setOrigem(String origem) { this.origem = origem; }
    public void setVersaoApi(String versaoApi) { this.versaoApi = versaoApi; }
    public void setVersaoMapeamento(Short versaoMapeamento) { this.versaoMapeamento = versaoMapeamento; }
    public void setReferenciaInicio(LocalDate referenciaInicio) { this.referenciaInicio = referenciaInicio; }
    public void setReferenciaFim(LocalDate referenciaFim) { this.referenciaFim = referenciaFim; }
    public void setHashConteudo(byte[] hashConteudo) { this.hashConteudo = hashConteudo; }
    public void setArquivoBruto(String arquivoBruto) { this.arquivoBruto = arquivoBruto; }
    public void setStatus(String status) { this.status = status; }
    public void setIniciadaEm(OffsetDateTime iniciadaEm) { this.iniciadaEm = iniciadaEm; }
    public void setConcluidaEm(OffsetDateTime concluidaEm) { this.concluidaEm = concluidaEm; }
    public void setLinhasLidas(Integer linhasLidas) { this.linhasLidas = linhasLidas; }
    public void setLinhasGravadas(Integer linhasGravadas) { this.linhasGravadas = linhasGravadas; }
    public void setErro(String erro) { this.erro = erro; }
}
