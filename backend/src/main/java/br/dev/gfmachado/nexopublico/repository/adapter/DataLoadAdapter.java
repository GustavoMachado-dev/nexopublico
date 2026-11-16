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

/** Each method runs in its own transaction (REQUIRES_NEW): the data load record survives the load's failure. */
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
        c.setSource(created.source().name());
        c.setResource(created.resource());
        c.setOrigin(created.origin());
        c.setApiVersion("v2");
        c.setMappingVersion((short) created.mappingVersion());
        c.setReferenceStart(created.referenceStart());
        c.setReferenceEnd(created.referenceEnd());
        c.setContentHash(created.contentHash());
        c.setRawFile(created.rawFile());
        c.setStatus("EM_ANDAMENTO");
        c.setStartedAt(OffsetDateTime.now());
        return jpa.save(c).getId();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void complete(int loadId, int rowsRead, int rowsWritten) {
        complete(loadId, rowsRead, rowsWritten, null, null);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void complete(int loadId, int rowsRead, int rowsWritten, List<String> columns, String warning) {
        DataLoadEntity c = jpa.getReferenceById(loadId);
        c.setStatus("CONCLUIDA");
        c.setCompletedAt(OffsetDateTime.now());
        c.setRowsRead(rowsRead);
        c.setRowsWritten(rowsWritten);
        c.setColumns(columns);
        c.setWarning(warning);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(int loadId, String error) {
        DataLoadEntity c = jpa.getReferenceById(loadId);
        c.setStatus("FALHOU");
        c.setCompletedAt(OffsetDateTime.now());
        c.setError(clamp(error));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void reject(int loadId, DataLoadRejectedException.Reason reason, String message) {
        DataLoadEntity c = jpa.getReferenceById(loadId);
        c.setStatus("RECUSADA");
        c.setReason(reason.name());
        c.setCompletedAt(OffsetDateTime.now());
        c.setError(clamp(message));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LatestDataLoad> lastCompleted(String resource, String origin) {
        return jpa.findFirstByResourceAndOriginAndStatusOrderByIdDesc(resource, origin, "CONCLUIDA")
                .map(c -> new LatestDataLoad(c.getContentHash(), c.getMappingVersion(), c.getRowsRead(),
                        c.getRowsWritten(), c.getColumns()));
    }

    private static String clamp(String text) {
        return text == null ? null : text.substring(0, Math.min(text.length(), MAX_ERROR_SIZE));
    }
}
