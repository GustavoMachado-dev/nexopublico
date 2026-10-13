package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.NovaCarga;
import br.dev.gfmachado.nexopublico.core.port.CargaPorta;
import br.dev.gfmachado.nexopublico.repository.entity.CargaEntity;
import br.dev.gfmachado.nexopublico.repository.jpa.CargaJpaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Optional;

/** Cada método numa transação própria (REQUIRES_NEW): o registro da carga sobrevive à falha dela. */
@Component
public class CargaAdapter implements CargaPorta {

    private static final int TAMANHO_MAXIMO_ERRO = 4000;

    private final CargaJpaRepository jpa;

    public CargaAdapter(CargaJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int iniciar(NovaCarga nova) {
        CargaEntity c = new CargaEntity();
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
        CargaEntity c = jpa.getReferenceById(cargaId);
        c.setStatus("CONCLUIDA");
        c.setConcluidaEm(OffsetDateTime.now());
        c.setLinhasLidas(linhasLidas);
        c.setLinhasGravadas(linhasGravadas);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void falhar(int cargaId, String erro) {
        CargaEntity c = jpa.getReferenceById(cargaId);
        c.setStatus("FALHOU");
        c.setConcluidaEm(OffsetDateTime.now());
        c.setErro(erro == null ? null : erro.substring(0, Math.min(erro.length(), TAMANHO_MAXIMO_ERRO)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<byte[]> hashUltimaConcluida(String recurso, String origem) {
        return jpa.findFirstByRecursoAndOrigemAndStatusOrderByIdDesc(recurso, origem, "CONCLUIDA")
                .map(CargaEntity::getHashConteudo);
    }
}
