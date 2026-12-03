package br.dev.gfmachado.nexopublico.repository.jpa;

import br.dev.gfmachado.nexopublico.repository.entity.LegislativeTermEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository of the legislative terms. */
public interface LegislativeTermJpaRepository extends JpaRepository<LegislativeTermEntity, Short> {}
