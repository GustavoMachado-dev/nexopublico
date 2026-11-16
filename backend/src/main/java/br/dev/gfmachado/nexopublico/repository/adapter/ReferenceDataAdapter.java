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

    private final LegislativeTermJpaRepository terms;
    private final PartyJpaRepository parties;

    public ReferenceDataAdapter(LegislativeTermJpaRepository terms, PartyJpaRepository parties) {
        this.terms = terms;
        this.parties = parties;
    }

    @Override
    @Transactional
    public int saveTerms(List<LegislativeTerm> items) {
        terms.saveAll(items.stream()
                .map(l -> new LegislativeTermEntity((short) l.id(), l.startDate(), l.endDate()))
                .toList());
        return items.size();
    }

    @Override
    @Transactional
    public int saveParties(List<Party> items, int loadId) {
        OffsetDateTime now = OffsetDateTime.now();
        for (Party p : items) {
            PartyEntity entity = parties.findByChamberId(p.chamberId()).orElseGet(PartyEntity::new);
            entity.update(p.chamberId(), p.acronym(), p.name(), loadId, now);
            parties.save(entity);
        }
        return items.size();
    }
}
