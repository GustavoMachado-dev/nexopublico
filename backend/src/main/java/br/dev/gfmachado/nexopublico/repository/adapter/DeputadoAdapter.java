package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.DeputadoResumo;
import br.dev.gfmachado.nexopublico.core.port.DeputadoPorta;
import br.dev.gfmachado.nexopublico.repository.jpa.DeputadoJpaRepository;
import br.dev.gfmachado.nexopublico.repository.mapping.DeputadoEntityMapper;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class DeputadoAdapter implements DeputadoPorta {

    private final DeputadoJpaRepository jpa;

    public DeputadoAdapter(DeputadoJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<DeputadoResumo> buscarPorIdCamara(int idCamara) {
        return jpa.findByIdCamara(idCamara).map(DeputadoEntityMapper::toResumo);
    }
}
