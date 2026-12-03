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

/**
 * JPA entity of {@code controle.carga}: one row per data load, with source, resource, versions, hash, counts and
 * status.
 */
@Entity
@Table(schema = "controle", name = "carga")
public class DataLoadEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "fonte", nullable = false) private String source;
    @Column(name = "recurso", nullable = false) private String resource;
    @Column(name = "origem", nullable = false) private String origin;
    @Column(name = "versao_api", nullable = false) private String apiVersion;
    @Column(name = "versao_mapeamento", nullable = false) private Short mappingVersion;
    @Column(name = "referencia_inicio") private LocalDate referenceStart;
    @Column(name = "referencia_fim") private LocalDate referenceEnd;
    @Column(name = "hash_conteudo") private byte[] contentHash;
    @Column(name = "arquivo_bruto") private String rawFile;
    @Column(name = "status", nullable = false) private String status;
    @Column(name = "iniciada_em", nullable = false) private OffsetDateTime startedAt;
    @Column(name = "concluida_em") private OffsetDateTime completedAt;
    @Column(name = "linhas_lidas") private Integer rowsRead;
    @Column(name = "linhas_gravadas") private Integer rowsWritten;
    @Column(name = "erro") private String error;
    /** FORMATO or SANIDADE when the status is RECUSADA. */
    @Column(name = "motivo") private String reason;
    @Column(name = "colunas") @JdbcTypeCode(SqlTypes.ARRAY) private List<String> columns;
    @Column(name = "aviso") private String warning;

    public Integer getId() { return id; }
    public byte[] getContentHash() { return contentHash; }
    public Short getMappingVersion() { return mappingVersion; }
    public Integer getRowsRead() { return rowsRead; }
    public Integer getRowsWritten() { return rowsWritten; }
    public List<String> getColumns() { return columns; }

    public void setSource(String source) { this.source = source; }
    public void setResource(String resource) { this.resource = resource; }
    public void setOrigin(String origin) { this.origin = origin; }
    public void setApiVersion(String apiVersion) { this.apiVersion = apiVersion; }
    public void setMappingVersion(Short mappingVersion) { this.mappingVersion = mappingVersion; }
    public void setReferenceStart(LocalDate referenceStart) { this.referenceStart = referenceStart; }
    public void setReferenceEnd(LocalDate referenceEnd) { this.referenceEnd = referenceEnd; }
    public void setContentHash(byte[] contentHash) { this.contentHash = contentHash; }
    public void setRawFile(String rawFile) { this.rawFile = rawFile; }
    public void setStatus(String status) { this.status = status; }
    public void setStartedAt(OffsetDateTime startedAt) { this.startedAt = startedAt; }
    public void setCompletedAt(OffsetDateTime completedAt) { this.completedAt = completedAt; }
    public void setRowsRead(Integer rowsRead) { this.rowsRead = rowsRead; }
    public void setRowsWritten(Integer rowsWritten) { this.rowsWritten = rowsWritten; }
    public void setError(String error) { this.error = error; }
    public void setReason(String reason) { this.reason = reason; }
    public void setColumns(List<String> columns) { this.columns = columns; }
    public void setWarning(String warning) { this.warning = warning; }
}
