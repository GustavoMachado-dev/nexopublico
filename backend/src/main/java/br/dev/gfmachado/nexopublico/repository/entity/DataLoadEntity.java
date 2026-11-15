package br.dev.gfmachado.nexopublico.repository.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

@Entity
@Table(schema = "controle", name = "carga")
public class DataLoadEntity {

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
    /** FORMATO ou SANIDADE quando o status é RECUSADA. */
    private String motivo;
    @JdbcTypeCode(SqlTypes.ARRAY) private List<String> colunas;
    private String aviso;

    public Integer getId() { return id; }
    public byte[] getHashConteudo() { return hashConteudo; }
    public Short getVersaoMapeamento() { return versaoMapeamento; }
    public Integer getLinhasLidas() { return linhasLidas; }
    public Integer getLinhasGravadas() { return linhasGravadas; }
    public List<String> getColunas() { return colunas; }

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
    public void setMotivo(String motivo) { this.motivo = motivo; }
    public void setColunas(List<String> colunas) { this.colunas = colunas; }
    public void setAviso(String aviso) { this.aviso = aviso; }
}
