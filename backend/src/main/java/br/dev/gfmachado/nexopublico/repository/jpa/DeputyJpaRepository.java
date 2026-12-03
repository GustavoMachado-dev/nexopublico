package br.dev.gfmachado.nexopublico.repository.jpa;

import br.dev.gfmachado.nexopublico.repository.entity.DeputyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Spring Data repository of the deputies. */
public interface DeputyJpaRepository extends JpaRepository<DeputyEntity, Integer> {

    Optional<DeputyEntity> findByChamberId(Integer chamberId);
}
