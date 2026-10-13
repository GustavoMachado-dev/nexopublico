package br.dev.gfmachado.nexopublico.repository.jpa;

import br.dev.gfmachado.nexopublico.repository.entity.DeputadoEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DeputadoJpaRepository extends JpaRepository<DeputadoEntity, Integer> {

    Optional<DeputadoEntity> findByIdCamara(Integer idCamara);
}
