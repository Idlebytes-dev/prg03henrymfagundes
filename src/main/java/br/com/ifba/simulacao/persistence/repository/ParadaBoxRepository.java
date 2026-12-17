package br.com.ifba.simulacao.persistence.repository;

import br.com.ifba.simulacao.persistence.entity.ParadaBoxEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParadaBoxRepository extends JpaRepository<ParadaBoxEntity, Long> {
    List<ParadaBoxEntity> findByCorridaIdOrderByVoltaAsc(Long corridaId);
}
