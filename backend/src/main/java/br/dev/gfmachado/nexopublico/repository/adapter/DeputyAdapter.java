package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.DeputySummary;
import br.dev.gfmachado.nexopublico.core.port.DeputyPort;
import br.dev.gfmachado.nexopublico.repository.jpa.DeputyJpaRepository;
import br.dev.gfmachado.nexopublico.repository.mapping.DeputyEntityMapper;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class DeputyAdapter implements DeputyPort {

    private final DeputyJpaRepository jpa;

    public DeputyAdapter(DeputyJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<DeputySummary> findByChamberId(int chamberId) {
        return jpa.findByChamberId(chamberId).map(DeputyEntityMapper::toSummary);
    }
}
