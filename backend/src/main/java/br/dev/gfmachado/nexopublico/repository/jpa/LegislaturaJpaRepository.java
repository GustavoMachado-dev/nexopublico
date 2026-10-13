package br.dev.gfmachado.nexopublico.repository.jpa;

import br.dev.gfmachado.nexopublico.repository.entity.LegislaturaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LegislaturaJpaRepository extends JpaRepository<LegislaturaEntity, Short> {}
