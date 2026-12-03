package br.dev.gfmachado.nexopublico.repository.jpa;

import br.dev.gfmachado.nexopublico.repository.entity.DataLoadEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Spring Data repository of the data loads. */
public interface DataLoadJpaRepository extends JpaRepository<DataLoadEntity, Integer> {

    Optional<DataLoadEntity> findFirstByResourceAndOriginAndStatusOrderByIdDesc(String resource, String origin, String status);
}
