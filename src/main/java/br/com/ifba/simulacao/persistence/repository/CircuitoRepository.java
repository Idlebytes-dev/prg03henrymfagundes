package br.com.ifba.simulacao.persistence.repository;

import br.com.ifba.simulacao.persistence.entity.CircuitoEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CircuitoRepository extends JpaRepository<CircuitoEntity, Long> {
    @EntityGraph(attributePaths = "calibracaoPit")
    Optional<CircuitoEntity> findByCodigo(String codigo);
}
