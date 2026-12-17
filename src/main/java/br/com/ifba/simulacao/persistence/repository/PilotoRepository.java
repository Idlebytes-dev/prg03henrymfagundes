package br.com.ifba.simulacao.persistence.repository;

import br.com.ifba.simulacao.persistence.entity.PilotoEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PilotoRepository extends JpaRepository<PilotoEntity, Long> {
    Optional<PilotoEntity> findByNumeroCarro(Integer numeroCarro);

    List<PilotoEntity> findByEquipeIdOrderByNumeroCarroAsc(Long equipeId);
}
