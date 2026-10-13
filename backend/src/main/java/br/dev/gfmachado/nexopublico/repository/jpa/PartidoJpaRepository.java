package br.dev.gfmachado.nexopublico.repository.jpa;

import br.dev.gfmachado.nexopublico.repository.entity.PartidoEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PartidoJpaRepository extends JpaRepository<PartidoEntity, Short> {

    Optional<PartidoEntity> findByIdCamara(Integer idCamara);
}
