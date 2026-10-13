package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.Legislatura;
import br.dev.gfmachado.nexopublico.core.model.Partido;
import br.dev.gfmachado.nexopublico.core.port.CadastroBasicoPorta;
import br.dev.gfmachado.nexopublico.repository.entity.LegislaturaEntity;
import br.dev.gfmachado.nexopublico.repository.entity.PartidoEntity;
import br.dev.gfmachado.nexopublico.repository.jpa.LegislaturaJpaRepository;
import br.dev.gfmachado.nexopublico.repository.jpa.PartidoJpaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

/** Volumes pequenos (dezenas de linhas): JPA com "busca ou cria" é suficiente. */
@Component
public class CadastroBasicoAdapter implements CadastroBasicoPorta {

    private final LegislaturaJpaRepository legislaturas;
    private final PartidoJpaRepository partidos;

    public CadastroBasicoAdapter(LegislaturaJpaRepository legislaturas, PartidoJpaRepository partidos) {
        this.legislaturas = legislaturas;
        this.partidos = partidos;
    }

    @Override
    @Transactional
    public int salvarLegislaturas(List<Legislatura> lista) {
        legislaturas.saveAll(lista.stream()
                .map(l -> new LegislaturaEntity((short) l.id(), l.dataInicio(), l.dataFim()))
                .toList());
        return lista.size();
    }

    @Override
    @Transactional
    public int salvarPartidos(List<Partido> lista, int cargaId) {
        OffsetDateTime agora = OffsetDateTime.now();
        for (Partido p : lista) {
            PartidoEntity entidade = partidos.findByIdCamara(p.idCamara()).orElseGet(PartidoEntity::new);
            entidade.atualizar(p.idCamara(), p.sigla(), p.nome(), cargaId, agora);
            partidos.save(entidade);
        }
        return lista.size();
    }
}
