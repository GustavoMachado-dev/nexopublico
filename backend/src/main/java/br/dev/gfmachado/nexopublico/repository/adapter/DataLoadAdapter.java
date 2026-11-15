package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException;
import br.dev.gfmachado.nexopublico.core.model.NewDataLoad;
import br.dev.gfmachado.nexopublico.core.port.DataLoadPort;
import br.dev.gfmachado.nexopublico.repository.entity.DataLoadEntity;
import br.dev.gfmachado.nexopublico.repository.jpa.DataLoadJpaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Cada método numa transação própria (REQUIRES_NEW): o registro da carga sobrevive à falha dela. */
@Component
public class DataLoadAdapter implements DataLoadPort {

    private static final int MAX_ERROR_SIZE = 4000;

    private final DataLoadJpaRepository jpa;

    public DataLoadAdapter(DataLoadJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int start(NewDataLoad created) {
        DataLoadEntity c = new DataLoadEntity();
        c.setSource(created.fonte().name());
        c.setResource(created.recurso());
        c.setOrigin(created.origem());
        c.setApiVersion("v2");
        c.setMappingVersion((short) created.versaoMapeamento());
        c.setReferenceStart(created.referenciaInicio());
        c.setReferenceEnd(created.referenciaFim());
        c.setContentHash(created.hashConteudo());
        c.setRawFile(created.arquivoBruto());
        c.setStatus("EM_ANDAMENTO");
        c.setStartedAt(OffsetDateTime.now());
        return jpa.save(c).getId();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void complete(int cargaId, int linhasLidas, int linhasGravadas) {
        complete(cargaId, linhasLidas, linhasGravadas, null, null);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void complete(int cargaId, int linhasLidas, int linhasGravadas, List<String> colunas, String aviso) {
        DataLoadEntity c = jpa.getReferenceById(cargaId);
        c.setStatus("CONCLUIDA");
        c.setCompletedAt(OffsetDateTime.now());
        c.setRowsRead(linhasLidas);
        c.setRowsWritten(linhasGravadas);
        c.setColumns(colunas);
        c.setWarning(aviso);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(int cargaId, String erro) {
        DataLoadEntity c = jpa.getReferenceById(cargaId);
        c.setStatus("FALHOU");
        c.setCompletedAt(OffsetDateTime.now());
        c.setError(clamp(erro));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void reject(int cargaId, DataLoadRejectedException.Reason motivo, String mensagem) {
        DataLoadEntity c = jpa.getReferenceById(cargaId);
        c.setStatus("RECUSADA");
        c.setReason(motivo.name());
        c.setCompletedAt(OffsetDateTime.now());
        c.setError(clamp(mensagem));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LatestDataLoad> lastCompleted(String recurso, String origem) {
        return jpa.findFirstByRecursoAndOrigemAndStatusOrderByIdDesc(recurso, origem, "CONCLUIDA")
                .map(c -> new LatestDataLoad(c.getContentHash(), c.getMappingVersion(), c.getRowsRead(),
                        c.getRowsWritten(), c.getColumns()));
    }

    private static String clamp(String texto) {
        return texto == null ? null : texto.substring(0, Math.min(texto.length(), MAX_ERROR_SIZE));
    }
}
