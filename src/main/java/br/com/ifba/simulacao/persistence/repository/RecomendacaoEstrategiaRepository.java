package br.com.ifba.simulacao.persistence.repository;

import br.com.ifba.simulacao.persistence.entity.RecomendacaoEstrategiaEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecomendacaoEstrategiaRepository extends JpaRepository<RecomendacaoEstrategiaEntity, Long> {
    List<RecomendacaoEstrategiaEntity> findByCorridaIdOrderByVoltaAvaliacaoAsc(Long corridaId);
}
