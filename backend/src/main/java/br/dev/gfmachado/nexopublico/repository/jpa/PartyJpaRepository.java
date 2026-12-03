package br.dev.gfmachado.nexopublico.repository.jpa;

import br.dev.gfmachado.nexopublico.repository.entity.PartyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Spring Data repository of the parties. */
public interface PartyJpaRepository extends JpaRepository<PartyEntity, Short> {

    Optional<PartyEntity> findByChamberId(Integer chamberId);
}
