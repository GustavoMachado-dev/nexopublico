package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.LegislativeTerm;
import br.dev.gfmachado.nexopublico.core.model.Party;
import br.dev.gfmachado.nexopublico.core.port.ReferenceDataPort;
import br.dev.gfmachado.nexopublico.repository.entity.LegislativeTermEntity;
import br.dev.gfmachado.nexopublico.repository.entity.PartyEntity;
import br.dev.gfmachado.nexopublico.repository.jpa.LegislativeTermJpaRepository;
import br.dev.gfmachado.nexopublico.repository.jpa.PartyJpaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

/** Volumes pequenos (dezenas de linhas): JPA com "busca ou cria" é suficiente. */
@Component
public class ReferenceDataAdapter implements ReferenceDataPort {

    private final LegislativeTermJpaRepository legislaturas;
    private final PartyJpaRepository partidos;

    public ReferenceDataAdapter(LegislativeTermJpaRepository legislaturas, PartyJpaRepository partidos) {
        this.legislaturas = legislaturas;
        this.partidos = partidos;
    }

    @Override
    @Transactional
    public int saveTerms(List<LegislativeTerm> items) {
        legislaturas.saveAll(items.stream()
                .map(l -> new LegislativeTermEntity((short) l.id(), l.dataInicio(), l.dataFim()))
                .toList());
        return items.size();
    }

    @Override
    @Transactional
    public int saveParties(List<Party> items, int cargaId) {
        OffsetDateTime now = OffsetDateTime.now();
        for (Party p : items) {
            PartyEntity entidade = partidos.findByIdCamara(p.idCamara()).orElseGet(PartyEntity::new);
            entidade.update(p.idCamara(), p.sigla(), p.nome(), cargaId, now);
            partidos.save(entidade);
        }
        return items.size();
    }
}
