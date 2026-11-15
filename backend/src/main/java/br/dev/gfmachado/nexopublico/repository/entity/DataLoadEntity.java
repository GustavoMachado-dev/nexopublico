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
    public byte[] getContentHash() { return hashConteudo; }
    public Short getMappingVersion() { return versaoMapeamento; }
    public Integer getRowsRead() { return linhasLidas; }
    public Integer getRowsWritten() { return linhasGravadas; }
    public List<String> getColumns() { return colunas; }

    public void setSource(String fonte) { this.fonte = fonte; }
    public void setResource(String recurso) { this.recurso = recurso; }
    public void setOrigin(String origem) { this.origem = origem; }
    public void setApiVersion(String versaoApi) { this.versaoApi = versaoApi; }
    public void setMappingVersion(Short versaoMapeamento) { this.versaoMapeamento = versaoMapeamento; }
    public void setReferenceStart(LocalDate referenciaInicio) { this.referenciaInicio = referenciaInicio; }
    public void setReferenceEnd(LocalDate referenciaFim) { this.referenciaFim = referenciaFim; }
    public void setContentHash(byte[] hashConteudo) { this.hashConteudo = hashConteudo; }
    public void setRawFile(String arquivoBruto) { this.arquivoBruto = arquivoBruto; }
    public void setStatus(String status) { this.status = status; }
    public void setStartedAt(OffsetDateTime iniciadaEm) { this.iniciadaEm = iniciadaEm; }
    public void setCompletedAt(OffsetDateTime concluidaEm) { this.concluidaEm = concluidaEm; }
    public void setRowsRead(Integer linhasLidas) { this.linhasLidas = linhasLidas; }
    public void setRowsWritten(Integer linhasGravadas) { this.linhasGravadas = linhasGravadas; }
    public void setError(String erro) { this.erro = erro; }
    public void setReason(String motivo) { this.motivo = motivo; }
    public void setColumns(List<String> colunas) { this.colunas = colunas; }
    public void setWarning(String aviso) { this.aviso = aviso; }
}
