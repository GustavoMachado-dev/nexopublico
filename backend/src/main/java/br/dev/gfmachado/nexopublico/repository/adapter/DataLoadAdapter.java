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

    private static final int TAMANHO_MAXIMO_ERRO = 4000;

    private final DataLoadJpaRepository jpa;

    public DataLoadAdapter(DataLoadJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int iniciar(NewDataLoad nova) {
        DataLoadEntity c = new DataLoadEntity();
        c.setFonte(nova.fonte().name());
        c.setRecurso(nova.recurso());
        c.setOrigem(nova.origem());
        c.setVersaoApi("v2");
        c.setVersaoMapeamento((short) nova.versaoMapeamento());
        c.setReferenciaInicio(nova.referenciaInicio());
        c.setReferenciaFim(nova.referenciaFim());
        c.setHashConteudo(nova.hashConteudo());
        c.setArquivoBruto(nova.arquivoBruto());
        c.setStatus("EM_ANDAMENTO");
        c.setIniciadaEm(OffsetDateTime.now());
        return jpa.save(c).getId();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void concluir(int cargaId, int linhasLidas, int linhasGravadas) {
        concluir(cargaId, linhasLidas, linhasGravadas, null, null);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void concluir(int cargaId, int linhasLidas, int linhasGravadas, List<String> colunas, String aviso) {
        DataLoadEntity c = jpa.getReferenceById(cargaId);
        c.setStatus("CONCLUIDA");
        c.setConcluidaEm(OffsetDateTime.now());
        c.setLinhasLidas(linhasLidas);
        c.setLinhasGravadas(linhasGravadas);
        c.setColunas(colunas);
        c.setAviso(aviso);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void falhar(int cargaId, String erro) {
        DataLoadEntity c = jpa.getReferenceById(cargaId);
        c.setStatus("FALHOU");
        c.setConcluidaEm(OffsetDateTime.now());
        c.setErro(limitar(erro));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recusar(int cargaId, DataLoadRejectedException.Reason motivo, String mensagem) {
        DataLoadEntity c = jpa.getReferenceById(cargaId);
        c.setStatus("RECUSADA");
        c.setMotivo(motivo.name());
        c.setConcluidaEm(OffsetDateTime.now());
        c.setErro(limitar(mensagem));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LatestDataLoad> ultimaConcluida(String recurso, String origem) {
        return jpa.findFirstByRecursoAndOrigemAndStatusOrderByIdDesc(recurso, origem, "CONCLUIDA")
                .map(c -> new LatestDataLoad(c.getHashConteudo(), c.getVersaoMapeamento(), c.getLinhasLidas(),
                        c.getLinhasGravadas(), c.getColunas()));
    }

    private static String limitar(String texto) {
        return texto == null ? null : texto.substring(0, Math.min(texto.length(), TAMANHO_MAXIMO_ERRO));
    }
}
