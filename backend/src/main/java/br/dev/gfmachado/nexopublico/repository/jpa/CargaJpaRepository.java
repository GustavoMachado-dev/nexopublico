package br.dev.gfmachado.nexopublico.repository.jpa;

import br.dev.gfmachado.nexopublico.repository.entity.CargaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CargaJpaRepository extends JpaRepository<CargaEntity, Integer> {

    Optional<CargaEntity> findFirstByRecursoAndOrigemAndStatusOrderByIdDesc(String recurso, String origem, String status);
}
